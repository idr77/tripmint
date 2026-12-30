package com.tripmint.discover;

import com.tripmint.multimodal.TripCompareOptionResponse;
import com.tripmint.multimodal.TripCompareRequest;
import com.tripmint.multimodal.TripCompareResponse;
import com.tripmint.multimodal.TripCompareService;
import com.tripmint.multimodal.TripSortMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Discovers European destinations reachable within a user's budget by querying
 * {@link TripCompareService} concurrently with bounded Virtual Threads.
 * Intentionally non-transactional to avoid holding JDBC connections during provider I/O.
 */
@Service
public class DiscoverService {

	private static final Logger log = LoggerFactory.getLogger(DiscoverService.class);
	private static final int MAX_DESTINATIONS = 8;
	private static final int MAX_CONCURRENCY = 4;
	private static final long DESTINATION_TIMEOUT_SECONDS = 15L;
	private static final String DEFAULT_CURRENCY = "EUR";

	private static final List<CandidateDestination> CATALOG = List.of(
			new CandidateDestination("LON", "London", "GB"),
			new CandidateDestination("LIS", "Lisbon", "PT"),
			new CandidateDestination("BCN", "Barcelona", "ES"),
			new CandidateDestination("MAD", "Madrid", "ES"),
			new CandidateDestination("ROM", "Rome", "IT"),
			new CandidateDestination("AMS", "Amsterdam", "NL"),
			new CandidateDestination("BER", "Berlin", "DE"),
			new CandidateDestination("MIL", "Milan", "IT"),
			new CandidateDestination("NCE", "Nice", "FR"),
			new CandidateDestination("MRS", "Marseille", "FR"));

	private final TripCompareService tripCompareService;

	public DiscoverService(TripCompareService tripCompareService) {
		this.tripCompareService = tripCompareService;
	}

	public DiscoverResponse discover(DiscoverRequest request) {
		validateDates(request);

		List<CandidateDestination> candidates = selectCandidates(request.origin());
		List<DiscoverDestinationOption> matched = new ArrayList<>();
		Semaphore concurrencyLimit = new Semaphore(MAX_CONCURRENCY);

		try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
			List<DestinationCall> calls = new ArrayList<>(candidates.size());
			for (CandidateDestination candidate : candidates) {
				TripCompareRequest compareRequest = new TripCompareRequest(
						request.origin(),
						candidate.code(),
						request.departureDate(),
						request.returnDate(),
						request.passengers(),
						request.includeModes(),
						request.includeStay(),
						request.maxBudget(),
						request.sortBy());
				calls.add(new DestinationCall(
						candidate,
						executor.submit(() -> runBounded(concurrencyLimit, () -> tripCompareService.compare(compareRequest)))));
			}

			for (DestinationCall call : calls) {
				try {
					TripCompareResponse response = call.future().get(DESTINATION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
					if (response == null || response.options() == null || response.options().isEmpty()) {
						continue;
					}
					matched.add(toOption(call.candidate(), response.options().getFirst()));
				} catch (TimeoutException ex) {
					call.future().cancel(true);
					log.warn("Discover destination '{}' timed out after {} s", call.candidate().code(), DESTINATION_TIMEOUT_SECONDS);
				} catch (InterruptedException ex) {
					Thread.currentThread().interrupt();
					call.future().cancel(true);
					log.warn("Discover destination '{}' interrupted", call.candidate().code());
				} catch (ExecutionException ex) {
					Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
					log.warn("Discover destination '{}' failed: {}", call.candidate().code(), cause.getMessage());
				} catch (RuntimeException ex) {
					log.warn("Discover destination '{}' failed: {}", call.candidate().code(), ex.getMessage());
				}
			}
		}

		matched.sort(comparatorFor(request.sortBy()));
		String currency = matched.isEmpty() ? DEFAULT_CURRENCY : matched.getFirst().currency();

		return new DiscoverResponse(
				request.origin(),
				request.departureDate(),
				request.returnDate(),
				request.maxBudget(),
				currency,
				candidates.size(),
				matched.size(),
				List.copyOf(matched));
	}

	private void validateDates(DiscoverRequest request) {
		if (request.returnDate() != null && request.returnDate().isBefore(request.departureDate())) {
			throw new IllegalArgumentException("returnDate must be on or after departureDate");
		}
	}

	private List<CandidateDestination> selectCandidates(String origin) {
		return CATALOG.stream()
				.filter(candidate -> !candidate.code().equalsIgnoreCase(origin))
				.limit(MAX_DESTINATIONS)
				.toList();
	}

	private DiscoverDestinationOption toOption(CandidateDestination candidate, TripCompareOptionResponse best) {
		String bookingUrl = (best.bookingLinks() == null || best.bookingLinks().isEmpty())
				? null
				: best.bookingLinks().getFirst().url();
		String currency = best.currency() == null || best.currency().isBlank()
				? DEFAULT_CURRENCY
				: best.currency();
		return new DiscoverDestinationOption(
				candidate.code(),
				candidate.name(),
				candidate.countryCode(),
				best.mode(),
				best.carrierName(),
				best.totalTripPrice(),
				best.transportPrice(),
				best.stayPrice(),
				currency,
				best.totalDurationMinutes(),
				best.stops(),
				best.estimatedCo2Kg(),
				best.score(),
				bookingUrl);
	}

	private Comparator<DiscoverDestinationOption> comparatorFor(TripSortMode sortBy) {
		if (sortBy == TripSortMode.FASTEST) {
			return Comparator.comparingInt(DiscoverDestinationOption::totalDurationMinutes)
					.thenComparing(DiscoverDestinationOption::totalTripPrice);
		}
		if (sortBy == TripSortMode.BALANCED || sortBy == TripSortMode.GREEN) {
			return Comparator.comparingDouble(DiscoverDestinationOption::score).reversed()
					.thenComparing(DiscoverDestinationOption::totalTripPrice);
		}
		return Comparator.comparing(DiscoverDestinationOption::totalTripPrice)
				.thenComparingInt(DiscoverDestinationOption::totalDurationMinutes);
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

	private record CandidateDestination(String code, String name, String countryCode) {
	}

	private record DestinationCall(CandidateDestination candidate, Future<TripCompareResponse> future) {
	}
}
