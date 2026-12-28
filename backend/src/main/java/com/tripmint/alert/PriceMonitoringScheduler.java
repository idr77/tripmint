package com.tripmint.alert;

import com.tripmint.common.CabinClass;
import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.search.DateSlot;
import com.tripmint.search.FlexibleDateWindowGenerator;
import com.tripmint.search.FlexibleSearchProperties;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightProvider;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.SearchMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Background job that polls active saved searches and triggers price alerts (PRD-F3 §4.4 / ADR-05).
 * <p>
 * Deliberately NOT {@code @Transactional}: step 1 reads a bounded batch of active searches (via
 * {@link SavedSearchService}), step 2 performs provider calls strictly outside any transaction
 * (deduplicating identical requests within a cycle), and step 3 delegates each successful check to
 * the transactional {@link AlertEvaluationService}. A provider failure on one search is logged and
 * skipped without interrupting the others or persisting a corrupt snapshot.
 */
@Component
public class PriceMonitoringScheduler {

	private static final Logger log = LoggerFactory.getLogger(PriceMonitoringScheduler.class);
	static final int MAX_BATCH_SIZE = 50;

	private static final Comparator<FlightOffer> CHEAPEST_THEN_FASTEST = Comparator
			.comparing(FlightOffer::totalAmount)
			.thenComparingInt(FlightOffer::totalDurationMinutes)
			.thenComparing(FlightOffer::id);

	private final SavedSearchService savedSearchService;
	private final AlertEvaluationService alertEvaluationService;
	private final FlightProvider flightProvider;
	private final FlexibleDateWindowGenerator windowGenerator;
	private final FlexibleSearchProperties flexibleProperties;
	private final Clock clock;

	public PriceMonitoringScheduler(
			SavedSearchService savedSearchService,
			AlertEvaluationService alertEvaluationService,
			FlightProvider flightProvider,
			FlexibleDateWindowGenerator windowGenerator,
			FlexibleSearchProperties flexibleProperties,
			Clock clock) {
		this.savedSearchService = savedSearchService;
		this.alertEvaluationService = alertEvaluationService;
		this.flightProvider = flightProvider;
		this.windowGenerator = windowGenerator;
		this.flexibleProperties = flexibleProperties;
		this.clock = clock;
	}

	@Scheduled(cron = "${tripmint.alert.scheduler.cron:0 0 */6 * * *}")
	public void monitorPrices() {
		LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
		List<SavedSearch> active = savedSearchService.findActiveBatch(MAX_BATCH_SIZE);

		Map<SearchSignature, List<SavedSearch>> groups = new LinkedHashMap<>();
		for (SavedSearch saved : active) {
			if (isExpired(saved, today)) {
				savedSearchService.deactivate(saved.getId());
				log.info("Deactivated expired saved search {} ({} -> {})", saved.getId(), saved.getOrigin(), saved.getDestination());
				continue;
			}
			groups.computeIfAbsent(SearchSignature.from(saved), key -> new ArrayList<>()).add(saved);
		}

		for (Map.Entry<SearchSignature, List<SavedSearch>> entry : groups.entrySet()) {
			List<SavedSearch> group = entry.getValue();
			EvaluationResult result;
			try {
				result = evaluate(entry.getKey());
			} catch (ProviderTimeoutException | ExternalProviderException ex) {
				log.warn("Provider failure evaluating saved searches {}: {}", groupIds(group), ex.getMessage());
				continue;
			} catch (RuntimeException ex) {
				log.warn("Unexpected failure evaluating saved searches {}: {}", groupIds(group), ex.getMessage());
				continue;
			}
			if (result == null) {
				log.debug("No offers found for saved searches {}", groupIds(group));
				continue;
			}
			for (SavedSearch saved : group) {
				try {
					alertEvaluationService.recordCheckAndNotify(saved.getId(), result);
				} catch (RuntimeException ex) {
					log.warn("Failed to record check for saved search {}: {}", saved.getId(), ex.getMessage());
				}
			}
		}
	}

	/**
	 * Evaluates a single saved search outside any JDBC transaction (shared by manual check endpoint US-T24).
	 */
	public EvaluationResult evaluateSingle(SavedSearch saved) {
		return evaluate(SearchSignature.from(saved));
	}

	private EvaluationResult evaluate(SearchSignature signature) {
		if (signature.mode() == SearchMode.FIXED) {
			FlightSearchRequest request = new FlightSearchRequest(
					signature.origin(),
					signature.destination(),
					signature.departureDate(),
					signature.returnDate(),
					signature.passengers(),
					null,
					signature.cabinClass(),
					signature.maxStops());
			FlightOffer best = cheapest(flightProvider.searchFlights(request), signature.maxStops());
			if (best == null) {
				return null;
			}
			return new EvaluationResult(
					best.totalAmount(),
					best.currency(),
					best.airlineName(),
					flightProvider.providerName(),
					signature.departureDate(),
					signature.returnDate());
		}

		List<DateSlot> slots = windowGenerator.generateSlots(
				signature.windowStartDate(),
				signature.windowEndDate(),
				signature.stayDurationDays(),
				flexibleProperties.maxSlots());
		FlightOffer best = null;
		DateSlot bestSlot = null;
		for (DateSlot slot : slots) {
			FlightSearchRequest request = new FlightSearchRequest(
					signature.origin(),
					signature.destination(),
					slot.departureDate(),
					slot.returnDate(),
					signature.passengers(),
					null,
					signature.cabinClass(),
					signature.maxStops());
			FlightOffer slotBest = cheapest(flightProvider.searchFlights(request), signature.maxStops());
			if (slotBest != null && (best == null || slotBest.totalAmount().compareTo(best.totalAmount()) < 0)) {
				best = slotBest;
				bestSlot = slot;
			}
		}
		if (best == null) {
			return null;
		}
		return new EvaluationResult(
				best.totalAmount(),
				best.currency(),
				best.airlineName(),
				flightProvider.providerName(),
				bestSlot.departureDate(),
				bestSlot.returnDate());
	}

	private static FlightOffer cheapest(List<FlightOffer> offers, Integer maxStops) {
		return offers.stream()
				.filter(offer -> maxStops == null || offer.maxStopsAcrossSlices() <= maxStops)
				.min(CHEAPEST_THEN_FASTEST)
				.orElse(null);
	}

	private boolean isExpired(SavedSearch saved, LocalDate today) {
		if (saved.getSearchMode() == SearchMode.FIXED) {
			return saved.getDepartureDate() != null && saved.getDepartureDate().isBefore(today);
		}
		return saved.getWindowEndDate() != null && saved.getWindowEndDate().isBefore(today);
	}

	private static List<Long> groupIds(List<SavedSearch> group) {
		return group.stream().map(SavedSearch::getId).toList();
	}

	/** Request identity used to deduplicate provider calls across searches sharing the same criteria. */
	private record SearchSignature(
			SearchMode mode,
			String origin,
			String destination,
			LocalDate departureDate,
			LocalDate returnDate,
			LocalDate windowStartDate,
			LocalDate windowEndDate,
			Integer stayDurationDays,
			int passengers,
			CabinClass cabinClass,
			Integer maxStops) {

		static SearchSignature from(SavedSearch saved) {
			return new SearchSignature(
					saved.getSearchMode(),
					saved.getOrigin(),
					saved.getDestination(),
					saved.getDepartureDate(),
					saved.getReturnDate(),
					saved.getWindowStartDate(),
					saved.getWindowEndDate(),
					saved.getStayDurationDays(),
					saved.getPassengers(),
					saved.getCabinClass(),
					saved.getMaxStops());
		}
	}
}
