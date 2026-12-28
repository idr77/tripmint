package com.tripmint.multimodal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TripCompareServiceTest {

	private final TripScoringService scoringService = new TripScoringService();

	@Test
	void filtersByGlobalBudgetIncludingStay() {
		TransportProvider train = provider(TransportMode.TRAIN, "stub-train", List.of(
				new TrainTransportOption("t1", "stub-train", "Eurostar",
						new BigDecimal("120.00"), "EUR", 140, 0),
				new TrainTransportOption("t2", "stub-train", "TGV",
						new BigDecimal("260.00"), "EUR", 180, 1)));
		StayProvider stay = new StayProvider() {
			@Override
			public String providerName() {
				return "stub-stay";
			}

			@Override
			public Optional<StayEstimate> estimate(TripCompareRequest request, int nights) {
				return Optional.of(new StayEstimate("Hôtel (3 nuits)", nights, new BigDecimal("200.00"), "EUR"));
			}
		};

		TripCompareService service = new TripCompareService(List.of(train), stay, scoringService);
		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), LocalDate.of(2027, 5, 13),
				1, List.of(TransportMode.TRAIN), true, new BigDecimal("350.00"), TripSortMode.BALANCED);

		TripCompareResponse response = service.compare(request);
		assertThat(response.meta().nights()).isEqualTo(3);
		assertThat(response.meta().totalResults()).isEqualTo(1);
		assertThat(response.meta().filteredOutByBudget()).isEqualTo(1);
		assertThat(response.options().getFirst().totalTripPrice()).isEqualByComparingTo("320.00");
	}

	@Test
	void degradesGracefullyWhenOneProviderFails() {
		TransportProvider failingFlight = new TransportProvider() {
			@Override
			public TransportMode mode() {
				return TransportMode.FLIGHT;
			}

			@Override
			public String providerName() {
				return "failing-flight";
			}

			@Override
			public List<TransportOption> search(TripCompareRequest request) {
				throw new ExternalProviderException("flight down");
			}
		};
		TransportProvider workingTrain = provider(TransportMode.TRAIN, "stub-train", List.of(
				new TrainTransportOption("t1", "stub-train", "Eurostar",
						new BigDecimal("118.00"), "EUR", 140, 0)));

		TripCompareService service = new TripCompareService(
				List.of(failingFlight, workingTrain), new StubStayProvider(), scoringService);
		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), null,
				1, List.of(TransportMode.FLIGHT, TransportMode.TRAIN), false, null, TripSortMode.BALANCED);

		TripCompareResponse response = service.compare(request);
		assertThat(response.meta().degradedProviders()).containsExactly("failing-flight");
		assertThat(response.options()).hasSize(1);
		assertThat(response.options().getFirst().mode()).isEqualTo(TransportMode.TRAIN);
	}

	@Test
	void throwsTimeoutWhenAllTransportProvidersTimeOut() {
		TransportProvider timedOut = new TransportProvider() {
			@Override
			public TransportMode mode() {
				return TransportMode.FLIGHT;
			}

			@Override
			public String providerName() {
				return "slow-flight";
			}

			@Override
			public List<TransportOption> search(TripCompareRequest request) {
				throw new ProviderTimeoutException("timeout");
			}
		};

		TripCompareService service = new TripCompareService(
				List.of(timedOut), new StubStayProvider(), scoringService);
		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), null,
				1, List.of(TransportMode.FLIGHT), false, null, TripSortMode.BALANCED);

		assertThatThrownBy(() -> service.compare(request))
				.isInstanceOf(ProviderTimeoutException.class);
	}

	private static TransportProvider provider(
			TransportMode mode, String name, List<TransportOption> options) {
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
				return options;
			}
		};
	}
}
