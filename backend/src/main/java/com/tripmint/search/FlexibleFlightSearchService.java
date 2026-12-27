package com.tripmint.search;

import com.tripmint.search.CachingFlightProvider;
import com.tripmint.search.FlightProvider;
import com.tripmint.search.FlexibleSearchProperties;
import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.search.DateSlot;
import com.tripmint.search.FlexibleDateSlotOffer;
import com.tripmint.search.FlexibleFlightSearchRequest;
import com.tripmint.search.FlexibleFlightSearchResponse;
import com.tripmint.search.FlexibleSearchMeta;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.pricing.PriceSnapshotService;
import com.tripmint.pricing.SnapshotSource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class FlexibleFlightSearchService {

	private static final Logger log = LoggerFactory.getLogger(FlexibleFlightSearchService.class);
	private static final String DEFAULT_CURRENCY = "EUR";
	private static final Comparator<FlightOffer> CHEAPEST_THEN_FASTEST = Comparator
			.comparing(FlightOffer::totalAmount)
			.thenComparingInt(FlightOffer::totalDurationMinutes)
			.thenComparing(FlightOffer::id);
	private static final Comparator<FlexibleDateSlotOffer> SLOT_RANKING = Comparator
			.comparing((FlexibleDateSlotOffer slot) -> slot.bestOffer().totalAmount())
			.thenComparingInt(slot -> slot.bestOffer().totalDurationMinutes())
			.thenComparing(FlexibleDateSlotOffer::departureDate);

	private final FlightProvider flightProvider;
	private final FlexibleDateWindowGenerator windowGenerator;
	private final SearchLogService searchLogService;
	private final PriceSnapshotService priceSnapshotService;
	private final FlexibleSearchProperties properties;
	private final Clock clock;

	public FlexibleFlightSearchService(
			FlightProvider flightProvider,
			FlexibleDateWindowGenerator windowGenerator,
			SearchLogService searchLogService,
			PriceSnapshotService priceSnapshotService,
			FlexibleSearchProperties properties,
			Clock clock) {
		this.flightProvider = flightProvider;
		this.windowGenerator = windowGenerator;
		this.searchLogService = searchLogService;
		this.priceSnapshotService = priceSnapshotService;
		this.properties = properties;
		this.clock = clock;
	}

	/**
	 * Deliberately NOT @Transactional so HikariCP JDBC connections are never held
	 * while iterating through external provider HTTP calls.
	 */
	public FlexibleFlightSearchResponse searchFlexible(FlexibleFlightSearchRequest request) {
		List<DateSlot> candidateSlots = windowGenerator.generateSlots(
				request.windowStartDate(),
				request.windowEndDate(),
				request.stayDurationDays(),
				properties.maxSlots());

		Instant startTime = clock.instant();
		Instant deadline = startTime.plus(properties.timeBudget());

		List<FlexibleDateSlotOffer> matchingSlots = new ArrayList<>();
		int evaluatedSlots = 0;
		int filteredOutByBudget = 0;
		int failedSlots = 0;
		int timeoutFailures = 0;
		int cacheHits = 0;
		BigDecimal cheapestAvailablePrice = null;
		LocalDate cheapestAvailableDepartureDate = null;
		LocalDate cheapestAvailableReturnDate = null;
		String currency = DEFAULT_CURRENCY;
		ProviderTimeoutException lastTimeout = null;
		ExternalProviderException lastProviderError = null;

		for (int i = 0; i < candidateSlots.size(); i++) {
			DateSlot slot = candidateSlots.get(i);
			if (i > 0 && !clock.instant().isBefore(deadline)) {
				int skipped = candidateSlots.size() - i;
				failedSlots += skipped;
				timeoutFailures += skipped;
				log.warn(
						"Flexible search time budget ({}) exceeded after {} slots for {} -> {}; skipping {} remaining slots",
						properties.timeBudget(),
						i,
						request.origin(),
						request.destination(),
						skipped);
				break;
			}

			FlightSearchRequest slotRequest = new FlightSearchRequest(
					request.origin(),
					request.destination(),
					slot.departureDate(),
					slot.returnDate(),
					request.passengers(),
					null,
					request.cabinClass(),
					request.maxStops());

			List<FlightOffer> rawOffers;
			try {
				CachingFlightProvider.CachedSearchResult lookup = fetchSlotOffers(slotRequest);
				rawOffers = lookup.offers();
				if (lookup.cacheHit()) {
					cacheHits++;
				}
			} catch (ProviderTimeoutException ex) {
				failedSlots++;
				timeoutFailures++;
				lastTimeout = ex;
				log.warn(
						"Slot {} -> {} ({}) timed out: {}",
						request.origin(),
						request.destination(),
						slot.departureDate(),
						ex.getMessage());
				continue;
			} catch (ExternalProviderException ex) {
				failedSlots++;
				lastProviderError = ex;
				log.warn(
						"Slot {} -> {} ({}) failed with provider error: {}",
						request.origin(),
						request.destination(),
						slot.departureDate(),
						ex.getMessage());
				continue;
			}

			evaluatedSlots++;
			List<FlightOffer> eligibleOffers = rawOffers.stream()
					.filter(offer -> matchesMaxStops(offer, request.maxStops()))
					.sorted(CHEAPEST_THEN_FASTEST)
					.toList();

			if (eligibleOffers.isEmpty()) {
				continue;
			}

			FlightOffer bestOffer = eligibleOffers.getFirst();
			if (cheapestAvailablePrice == null
					|| bestOffer.totalAmount().compareTo(cheapestAvailablePrice) < 0) {
				cheapestAvailablePrice = bestOffer.totalAmount();
				cheapestAvailableDepartureDate = slot.departureDate();
				cheapestAvailableReturnDate = slot.returnDate();
				currency = bestOffer.currency();
			}

			if (request.maxBudget() == null) {
				matchingSlots.add(new FlexibleDateSlotOffer(
						slot.departureDate(),
						slot.returnDate(),
						null,
						eligibleOffers.size(),
						bestOffer));
			} else if (bestOffer.totalAmount().compareTo(request.maxBudget()) <= 0) {
				int withinBudgetCount = (int) eligibleOffers.stream()
						.filter(offer -> offer.totalAmount().compareTo(request.maxBudget()) <= 0)
						.count();
				BigDecimal budgetDelta = bestOffer.totalAmount()
						.subtract(request.maxBudget())
						.setScale(2, RoundingMode.HALF_UP);
				matchingSlots.add(new FlexibleDateSlotOffer(
						slot.departureDate(),
						slot.returnDate(),
						budgetDelta,
						withinBudgetCount,
						bestOffer));
			} else {
				filteredOutByBudget++;
			}
		}

		if (evaluatedSlots == 0 && failedSlots > 0) {
			if (timeoutFailures == failedSlots) {
				throw lastTimeout != null
						? lastTimeout
						: new ProviderTimeoutException("All flexible search slots timed out");
			}
			throw lastProviderError != null
					? lastProviderError
					: new ExternalProviderException("All flexible search slots failed");
		}

		List<FlexibleDateSlotOffer> sortedSlots = matchingSlots.stream()
				.sorted(SLOT_RANKING)
				.toList();

		String providerName = flightProvider.providerName();
		recordFlexibleSearchSafely(request, sortedSlots.size(), cheapestAvailablePrice, providerName);
		recordSnapshotSafely(
				request,
				cheapestAvailableDepartureDate,
				cheapestAvailableReturnDate,
				cheapestAvailablePrice,
				currency,
				providerName);

		FlexibleSearchMeta meta = new FlexibleSearchMeta(
				request.origin(),
				request.destination(),
				request.windowStartDate(),
				request.windowEndDate(),
				request.stayDurationDays(),
				request.passengers(),
				request.maxBudget(),
				providerName,
				evaluatedSlots,
				sortedSlots.size(),
				filteredOutByBudget,
				failedSlots,
				cacheHits,
				cheapestAvailablePrice,
				cheapestAvailableDepartureDate,
				currency,
				clock.instant());

		return new FlexibleFlightSearchResponse(meta, sortedSlots);
	}

	private CachingFlightProvider.CachedSearchResult fetchSlotOffers(FlightSearchRequest slotRequest) {
		if (flightProvider instanceof CachingFlightProvider cachingProvider) {
			return cachingProvider.searchFlightsTracked(slotRequest);
		}
		return new CachingFlightProvider.CachedSearchResult(flightProvider.searchFlights(slotRequest), false);
	}

	private static boolean matchesMaxStops(FlightOffer offer, Integer maxStops) {
		return maxStops == null || offer.maxStopsAcrossSlices() <= maxStops;
	}

	private void recordFlexibleSearchSafely(
			FlexibleFlightSearchRequest request,
			int resultsCount,
			BigDecimal cheapestPrice,
			String providerName) {
		try {
			searchLogService.recordFlexibleSearch(request, resultsCount, cheapestPrice, providerName);
		} catch (RuntimeException ex) {
			log.warn(
					"Failed to persist flexible search log for {} -> {} (provider={}): {}",
					request.origin(),
					request.destination(),
					providerName,
					ex.getMessage());
		}
	}

	private void recordSnapshotSafely(
			FlexibleFlightSearchRequest request,
			LocalDate departureDate,
			LocalDate returnDate,
			BigDecimal cheapestPrice,
			String currency,
			String providerName) {
		if (cheapestPrice == null || departureDate == null) {
			return;
		}
		try {
			priceSnapshotService.recordSnapshot(
					request.origin(),
					request.destination(),
					departureDate,
					returnDate,
					request.cabinClass(),
					cheapestPrice,
					currency,
					providerName,
					SnapshotSource.SEARCH);
		} catch (RuntimeException ex) {
			log.warn(
					"Failed to persist flexible price snapshot for {} -> {} (provider={}): {}",
					request.origin(),
					request.destination(),
					providerName,
					ex.getMessage());
		}
	}
}
