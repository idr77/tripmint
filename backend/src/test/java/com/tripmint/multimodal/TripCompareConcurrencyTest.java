package com.tripmint.multimodal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class TripCompareConcurrencyTest {

	private final TripScoringService scoringService = new TripScoringService();

	@Test
	void executesSlowProvidersConcurrentlyOnVirtualThreads() {
		AtomicInteger virtualThreadCount = new AtomicInteger();
		TransportProvider slowFlight = slowProvider(TransportMode.FLIGHT, "slow-flight", 250, virtualThreadCount,
				new FlightTransportOption("f1", "slow-flight", "Air Test", new BigDecimal("180.00"), "EUR", 95, 0));
		TransportProvider slowTrain = slowProvider(TransportMode.TRAIN, "slow-train", 250, virtualThreadCount,
				new TrainTransportOption("t1", "slow-train", "Eurostar", new BigDecimal("118.00"), "EUR", 140, 0));

		TripCompareService service = new TripCompareService(
				List.of(slowFlight, slowTrain),
				new StubStayProvider(),
				scoringService,
				new TripCompareProperties(4, Duration.ofSeconds(2)));
		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), null,
				1, List.of(TransportMode.FLIGHT, TransportMode.TRAIN), false, null, TripSortMode.BALANCED);

		long startNanos = System.nanoTime();
		TripCompareResponse response = service.compare(request);
		long elapsedMs = Duration.ofNanos(System.nanoTime() - startNanos).toMillis();

		assertThat(response.options()).hasSize(2);
		assertThat(virtualThreadCount.get()).isEqualTo(2);
		// Sequential would take >= 500ms; concurrent execution should finish well under 450ms.
		assertThat(elapsedMs).isLessThan(450);
	}

	@Test
	void degradesTimedOutProviderWhileReturningFastProvider() {
		TransportProvider fastTrain = slowProvider(TransportMode.TRAIN, "fast-train", 10, new AtomicInteger(),
				new TrainTransportOption("t1", "fast-train", "Eurostar", new BigDecimal("118.00"), "EUR", 140, 0));
		TransportProvider hangingFlight = slowProvider(TransportMode.FLIGHT, "hanging-flight", 600, new AtomicInteger(),
				new FlightTransportOption("f1", "hanging-flight", "Air Slow", new BigDecimal("180.00"), "EUR", 95, 0));
		StayProvider slowStay = new StayProvider() {
			@Override
			public String providerName() {
				return "slow-stay";
			}

			@Override
			public Optional<StayEstimate> estimate(TripCompareRequest request, int nights) {
				sleep(600);
				return Optional.of(new StayEstimate("Late", nights, new BigDecimal("300.00"), "EUR"));
			}
		};

		TripCompareService service = new TripCompareService(
				List.of(fastTrain, hangingFlight),
				slowStay,
				scoringService,
				new TripCompareProperties(4, Duration.ofMillis(120)));
		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), LocalDate.of(2027, 5, 13),
				1, List.of(TransportMode.FLIGHT, TransportMode.TRAIN), true, null, TripSortMode.BALANCED);

		TripCompareResponse response = service.compare(request);
		assertThat(response.options()).hasSize(1);
		assertThat(response.options().getFirst().mode()).isEqualTo(TransportMode.TRAIN);
		assertThat(response.meta().degradedProviders()).containsExactlyInAnyOrder("hanging-flight", "slow-stay");
	}

	@Test
	void boundsMaxConcurrencyWithSemaphore() {
		AtomicInteger active = new AtomicInteger();
		AtomicInteger peak = new AtomicInteger();
		List<TransportProvider> providers = List.of(
				trackingProvider(TransportMode.FLIGHT, "p1", active, peak),
				trackingProvider(TransportMode.TRAIN, "p2", active, peak),
				trackingProvider(TransportMode.FLIGHT, "p3", active, peak),
				trackingProvider(TransportMode.TRAIN, "p4", active, peak));

		TripCompareService service = new TripCompareService(
				providers,
				new StubStayProvider(),
				scoringService,
				new TripCompareProperties(2, Duration.ofSeconds(2)));
		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), null,
				1, List.of(TransportMode.FLIGHT, TransportMode.TRAIN), false, null, TripSortMode.BALANCED);

		TripCompareResponse response = service.compare(request);
		assertThat(response.options()).hasSize(4);
		assertThat(peak.get()).isLessThanOrEqualTo(2);
	}

	private static TransportProvider slowProvider(
			TransportMode mode,
			String name,
			long delayMs,
			AtomicInteger virtualThreadCount,
			TransportOption option) {
		return new TransportProvider() {
			@Override
			public TransportMode mode() {
				return mode;
			}

			@Override
			public String providerName() {
				return name;
			}

			@Override
			public List<TransportOption> search(TripCompareRequest request) {
				if (Thread.currentThread().isVirtual()) {
					virtualThreadCount.incrementAndGet();
				}
				sleep(delayMs);
				return List.of(option);
			}
		};
	}

	private static TransportProvider trackingProvider(
			TransportMode mode,
			String name,
			AtomicInteger active,
			AtomicInteger peak) {
		return new TransportProvider() {
			@Override
			public TransportMode mode() {
				return mode;
			}

			@Override
			public String providerName() {
				return name;
			}

			@Override
			public List<TransportOption> search(TripCompareRequest request) {
				int current = active.incrementAndGet();
				peak.accumulateAndGet(current, Math::max);
				try {
					sleep(100);
					return List.of(new TrainTransportOption(
							name, name, "Carrier", new BigDecimal("100.00"), "EUR", 120, 0));
				} finally {
					active.decrementAndGet();
				}
			}
		};
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}
}
