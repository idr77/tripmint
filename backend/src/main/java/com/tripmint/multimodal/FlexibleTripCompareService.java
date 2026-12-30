package com.tripmint.multimodal;

import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.search.DateSlot;
import com.tripmint.search.FlexibleDateWindowGenerator;
import com.tripmint.search.FlexibleSearchProperties;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Evaluates multimodal trip comparisons across a flexible date window (US-F35 / US-T51).
 * Intentionally non-transactional so JDBC connections are never held across provider calls (ADR-05).
 */
@Service
public class FlexibleTripCompareService {

	private static final Logger log = LoggerFactory.getLogger(FlexibleTripCompareService.class);

	private final TripCompareService tripCompareService;
	private final FlexibleDateWindowGenerator windowGenerator;
	private final FlexibleSearchProperties properties;
	private final Clock clock;

	public FlexibleTripCompareService(
			TripCompareService tripCompareService,
			FlexibleDateWindowGenerator windowGenerator,
			FlexibleSearchProperties properties,
			Clock clock) {
		this.tripCompareService = tripCompareService;
		this.windowGenerator = windowGenerator;
		this.properties = properties;
		this.clock = clock;
	}

	public FlexibleTripCompareResponse compareFlexible(FlexibleTripCompareRequest request) {
		validateRequest(request);

		List<DateSlot> dateSlots = windowGenerator.generateSlots(
				request.windowStartDate(),
				request.windowEndDate(),
				request.stayDurationDays(),
				properties.maxSlots());

		List<FlexibleTripCompareSlot> matchedSlots = new ArrayList<>();
		int evaluatedSlots = 0;
		int filteredOutByBudget = 0;
		int failedSlots = 0;
		RuntimeException lastFailure = null;
		String currency = null;
		String dataSource = null;
		List<String> originCodes = null;

		for (DateSlot dateSlot : dateSlots) {
			// Pass maxBudget = null so we can count slots filtered out by budget accurately.
			TripCompareRequest slotRequest = new TripCompareRequest(
					request.origin(),
					request.destination(),
					dateSlot.departureDate(),
					dateSlot.returnDate(),
					request.passengers(),
					request.includeModes(),
					request.includeStay(),
					request.stayType(),
					request.stayTier(),
					null,
					request.sortBy(),
					request.alternativeOrigins());

			TripCompareResponse response;
			try {
				response = tripCompareService.compare(slotRequest);
			} catch (ProviderTimeoutException | ExternalProviderException ex) {
				failedSlots++;
				lastFailure = ex;
				log.warn("Flexible compare slot {} -> {} failed: {}",
						dateSlot.departureDate(), dateSlot.returnDate(), ex.getMessage());
				continue;
			}

			evaluatedSlots++;
			if (response.meta() != null) {
				if (dataSource == null && response.meta().dataSource() != null) {
					dataSource = response.meta().dataSource();
				}
				if (originCodes == null
						&& response.meta().originCodes() != null
						&& !response.meta().originCodes().isEmpty()) {
					originCodes = List.copyOf(response.meta().originCodes());
				}
			}

			List<TripCompareOptionResponse> options = response.options();
			if (options == null || options.isEmpty()) {
				continue;
			}

			TripCompareOptionResponse bestOption = options.getFirst();
			if (currency == null && bestOption.currency() != null) {
				currency = bestOption.currency();
			}

			if (request.maxBudget() == null) {
				matchedSlots.add(new FlexibleTripCompareSlot(
						dateSlot.departureDate(),
						dateSlot.returnDate(),
						null,
						options.size(),
						bestOption));
			} else if (bestOption.totalTripPrice().compareTo(request.maxBudget()) <= 0) {
				BigDecimal budgetDelta = bestOption.totalTripPrice()
						.subtract(request.maxBudget())
						.setScale(2, RoundingMode.HALF_UP);
				int matchingCount = (int) options.stream()
						.filter(opt -> opt.totalTripPrice().compareTo(request.maxBudget()) <= 0)
						.count();
				matchedSlots.add(new FlexibleTripCompareSlot(
						dateSlot.departureDate(),
						dateSlot.returnDate(),
						budgetDelta,
						matchingCount,
						bestOption));
			} else {
				filteredOutByBudget++;
			}
		}

		if (evaluatedSlots == 0 && failedSlots > 0 && lastFailure != null) {
			throw lastFailure;
		}

		List<FlexibleTripCompareSlot> sortedSlots = matchedSlots.stream()
				.sorted(slotComparator(request.sortBy()))
				.toList();

		if (originCodes == null) {
			List<String> fallbackOrigins = new ArrayList<>();
			fallbackOrigins.add(request.origin());
			fallbackOrigins.addAll(request.alternativeOrigins());
			originCodes = List.copyOf(fallbackOrigins);
		}

		FlexibleTripCompareResponse.FlexibleTripCompareMeta meta =
				new FlexibleTripCompareResponse.FlexibleTripCompareMeta(
						request.origin(),
						request.destination(),
						request.windowStartDate(),
						request.windowEndDate(),
						request.stayDurationDays(),
						request.passengers(),
						request.maxBudget(),
						request.includeModes(),
						request.sortBy(),
						evaluatedSlots,
						sortedSlots.size(),
						filteredOutByBudget,
						failedSlots,
						currency != null ? currency : "EUR",
						dataSource != null ? dataSource : "UNKNOWN",
						Instant.now(clock),
						originCodes);

		return new FlexibleTripCompareResponse(meta, sortedSlots);
	}

	private void validateRequest(FlexibleTripCompareRequest request) {
		if (request.origin().equals(request.destination())) {
			throw new IllegalArgumentException("origin and destination must be different");
		}
		if (request.windowEndDate().isBefore(request.windowStartDate())) {
			throw new IllegalArgumentException("windowEndDate must be on or after windowStartDate");
		}
	}

	private Comparator<FlexibleTripCompareSlot> slotComparator(TripSortMode sortBy) {
		return switch (sortBy) {
			case CHEAPEST -> Comparator
					.comparing((FlexibleTripCompareSlot slot) -> slot.bestOption().totalTripPrice())
					.thenComparing(FlexibleTripCompareSlot::departureDate);
			case FASTEST -> Comparator
					.comparingInt((FlexibleTripCompareSlot slot) -> slot.bestOption().totalDurationMinutes())
					.thenComparing(FlexibleTripCompareSlot::departureDate);
			case BALANCED, GREEN -> Comparator
					.comparingDouble((FlexibleTripCompareSlot slot) -> slot.bestOption().score())
					.reversed()
					.thenComparing(FlexibleTripCompareSlot::departureDate);
		};
	}
}
