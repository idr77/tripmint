package com.tripmint.search;

import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.pricing.PriceSnapshotService;
import com.tripmint.pricing.SnapshotSource;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class FlightSearchService {

	private static final Logger log = LoggerFactory.getLogger(FlightSearchService.class);
	private static final String DEFAULT_CURRENCY = "EUR";
	private static final int MAX_CONCURRENT_ORIGINS = 4;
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
		List<String> originCodes = new ArrayList<>();
		originCodes.add(request.origin());
		originCodes.addAll(request.alternativeOrigins());

		List<FlightOffer> rawOffers = originCodes.size() == 1
				? flightProvider.searchFlights(request)
				: searchAcrossOrigins(request, originCodes);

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
				clock.instant(),
				List.copyOf(originCodes));

		return new FlightSearchResponse(meta, filteredOffers);
	}

	private List<FlightOffer> searchAcrossOrigins(FlightSearchRequest request, List<String> originCodes) {
		Map<String, FlightOffer> uniqueById = new LinkedHashMap<>();
		List<FlightOffer> nullIdOffers = new ArrayList<>();
		int succeededOrigins = 0;
		int failedOrigins = 0;
		int timeoutFailures = 0;
		ProviderTimeoutException lastTimeout = null;
		ExternalProviderException lastProviderError = null;

		Semaphore concurrencyLimit = new Semaphore(MAX_CONCURRENT_ORIGINS);
		try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
			List<OriginCall> calls = new ArrayList<>(originCodes.size());
			for (String originCode : originCodes) {
				FlightSearchRequest originRequest = request.withOrigin(originCode);
				calls.add(new OriginCall(
						originCode,
						executor.submit(() -> runBounded(concurrencyLimit, () -> flightProvider.searchFlights(originRequest)))));
			}

			for (OriginCall call : calls) {
				try {
					List<FlightOffer> offers = call.future().get();
					succeededOrigins++;
					for (FlightOffer offer : offers) {
						if (offer.id() == null) {
							nullIdOffers.add(offer);
						} else {
							uniqueById.putIfAbsent(offer.id(), offer);
						}
					}
				} catch (InterruptedException ex) {
					Thread.currentThread().interrupt();
					call.future().cancel(true);
					failedOrigins++;
					timeoutFailures++;
					lastTimeout = new ProviderTimeoutException(
							"Interrupted while searching flights from " + call.originCode(), ex);
				} catch (ExecutionException ex) {
					Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
					failedOrigins++;
					if (cause instanceof ProviderTimeoutException timeoutEx) {
						timeoutFailures++;
						lastTimeout = timeoutEx;
					} else if (cause instanceof ExternalProviderException providerEx) {
						lastProviderError = providerEx;
					} else {
						lastProviderError = new ExternalProviderException(
								"Flight search failed for origin " + call.originCode(), cause);
					}
					log.warn(
							"Origin {} -> {} failed during multi-origin flight search: {}",
							call.originCode(),
							request.destination(),
							cause.getMessage());
				}
			}
		}

		if (succeededOrigins == 0 && failedOrigins > 0) {
			if (timeoutFailures == failedOrigins && lastTimeout != null) {
				throw lastTimeout;
			}
			throw lastProviderError != null
					? lastProviderError
					: new ExternalProviderException("All origin flight searches failed");
		}

		if (nullIdOffers.isEmpty()) {
			return List.copyOf(uniqueById.values());
		}
		List<FlightOffer> merged = new ArrayList<>(uniqueById.size() + nullIdOffers.size());
		merged.addAll(uniqueById.values());
		merged.addAll(nullIdOffers);
		return List.copyOf(merged);
	}

	private <T> T runBounded(Semaphore semaphore, ThrowingSupplier<T> task) throws Exception {
		semaphore.acquire();
		try {
			return task.get();
		} finally {
			semaphore.release();
		}
	}

	@FunctionalInterface
	private interface ThrowingSupplier<T> {
		T get() throws Exception;
	}

	private record OriginCall(String originCode, Future<List<FlightOffer>> future) {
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
