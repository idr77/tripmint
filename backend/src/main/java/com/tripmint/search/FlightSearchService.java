package com.tripmint.search;

import com.tripmint.search.FlightProvider;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.FlightSearchResponse;
import com.tripmint.search.SearchMeta;
import com.tripmint.pricing.PriceSnapshotService;
import com.tripmint.pricing.SnapshotSource;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class FlightSearchService {

	private static final Logger log = LoggerFactory.getLogger(FlightSearchService.class);
	private static final String DEFAULT_CURRENCY = "EUR";
	private static final Comparator<FlightOffer> CHEAPEST_THEN_FASTEST = Comparator
			.comparing(FlightOffer::totalAmount)
			.thenComparingInt(FlightOffer::totalDurationMinutes)
			.thenComparing(FlightOffer::id);

	private final FlightProvider flightProvider;
	private final SearchLogService searchLogService;
	private final PriceSnapshotService priceSnapshotService;
	private final Clock clock;

	public FlightSearchService(
			FlightProvider flightProvider,
			SearchLogService searchLogService,
			PriceSnapshotService priceSnapshotService,
			Clock clock) {
		this.flightProvider = flightProvider;
		this.searchLogService = searchLogService;
		this.priceSnapshotService = priceSnapshotService;
		this.clock = clock;
	}

	/**
	 * Deliberately NOT @Transactional so HikariCP JDBC connections are never held
	 * while waiting on external HTTP calls to the flight provider.
	 */
	public FlightSearchResponse search(FlightSearchRequest request) {
		List<FlightOffer> rawOffers = flightProvider.searchFlights(request);

		List<FlightOffer> eligibleOffers = rawOffers.stream()
				.filter(offer -> matchesMaxStops(offer, request.maxStops()))
				.sorted(CHEAPEST_THEN_FASTEST)
				.toList();

		BigDecimal cheapestAvailablePrice = eligibleOffers.isEmpty()
				? null
				: eligibleOffers.getFirst().totalAmount();
		String currency = eligibleOffers.isEmpty()
				? DEFAULT_CURRENCY
				: eligibleOffers.getFirst().currency();

		List<FlightOffer> filteredOffers = request.maxBudget() == null
				? eligibleOffers
				: eligibleOffers.stream()
						.filter(offer -> offer.totalAmount().compareTo(request.maxBudget()) <= 0)
						.toList();
		int filteredOutByBudget = eligibleOffers.size() - filteredOffers.size();

		String providerName = flightProvider.providerName();
		recordSearchSafely(request, filteredOffers.size(), cheapestAvailablePrice, providerName);
		recordSnapshotSafely(request, cheapestAvailablePrice, currency, providerName);

		SearchMeta meta = new SearchMeta(
				request.origin(),
				request.destination(),
				request.departureDate(),
				request.returnDate(),
				request.passengers(),
				request.maxBudget(),
				providerName,
				filteredOffers.size(),
				filteredOutByBudget,
				cheapestAvailablePrice,
				currency,
				clock.instant());

		return new FlightSearchResponse(meta, filteredOffers);
	}

	private boolean matchesMaxStops(FlightOffer offer, Integer maxStops) {
		return maxStops == null || offer.maxStopsAcrossSlices() <= maxStops;
	}

	private void recordSearchSafely(
			FlightSearchRequest request,
			int resultsCount,
			BigDecimal cheapestPrice,
			String providerName) {
		try {
			searchLogService.recordSearch(request, resultsCount, cheapestPrice, providerName);
		} catch (RuntimeException ex) {
			log.warn(
					"Failed to persist search log for {} -> {} (provider={}): {}",
					request.origin(),
					request.destination(),
					providerName,
					ex.getMessage());
		}
	}

	private void recordSnapshotSafely(
			FlightSearchRequest request,
			BigDecimal cheapestPrice,
			String currency,
			String providerName) {
		if (cheapestPrice == null) {
			return;
		}
		try {
			priceSnapshotService.recordSnapshot(
					request.origin(),
					request.destination(),
					request.departureDate(),
					request.returnDate(),
					request.cabinClass(),
					cheapestPrice,
					currency,
					providerName,
					SnapshotSource.SEARCH);
		} catch (RuntimeException ex) {
			log.warn(
					"Failed to persist price snapshot for {} -> {} (provider={}): {}",
					request.origin(),
					request.destination(),
					providerName,
					ex.getMessage());
		}
	}
}
