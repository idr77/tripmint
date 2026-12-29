package com.tripmint.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmint.common.CabinClass;
import com.tripmint.common.ProviderTimeoutException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class CompositeFlightProviderTest {

	@Test
	void fallsBackToSecondaryProviderWhenPrimaryFailsOrReturnsEmpty() {
		FlightSearchRequest req = new FlightSearchRequest(
				"PAR", "BCN", LocalDate.of(2027, 1, 11), null,
				1, null, CabinClass.ECONOMY, null);

		FlightOffer backup = new FlightOffer(
				"tp-1", "travelpayouts", new BigDecimal("72.00"), "EUR",
				"VY", "Vueling", null,
				List.of(new FlightSlice(
						SliceDirection.OUTBOUND, "ORY", "BCN",
						LocalDateTime.of(2027, 1, 11, 9, 0),
						LocalDateTime.of(2027, 1, 11, 10, 45),
						105, 0, List.of())));

		FlightProvider failingPrimary = new FlightProvider() {
			@Override
			public String providerName() {
				return "serpapi-google-flights";
			}

			@Override
			public List<FlightOffer> searchFlights(FlightSearchRequest request) {
				throw new ProviderTimeoutException("quota exceeded");
			}
		};

		FlightProvider secondary = new FlightProvider() {
			@Override
			public String providerName() {
				return "travelpayouts";
			}

			@Override
			public List<FlightOffer> searchFlights(FlightSearchRequest request) {
				return List.of(backup);
			}
		};

		CompositeFlightProvider composite = new CompositeFlightProvider(List.of(failingPrimary, secondary));
		List<FlightOffer> result = composite.searchFlights(req);

		assertThat(result).hasSize(1);
		assertThat(result.getFirst().provider()).isEqualTo("travelpayouts");
	}
}
