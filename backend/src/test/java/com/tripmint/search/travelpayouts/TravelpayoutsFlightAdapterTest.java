package com.tripmint.search.travelpayouts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tripmint.common.CabinClass;
import com.tripmint.common.ExternalProviderException;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightSearchRequest;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TravelpayoutsFlightAdapterTest {

	@Test
	void mapsCachedRealFaresFromAviasalesV3() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://api.travelpayouts.com");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		TravelpayoutsProperties props = new TravelpayoutsProperties(
				"https://api.travelpayouts.com", "test-token", Duration.ofSeconds(3), Duration.ofSeconds(10));
		TravelpayoutsFlightAdapter adapter = new TravelpayoutsFlightAdapter(builder.build(), props);

		server.expect(requestTo(org.hamcrest.Matchers.containsString("/aviasales/v3/prices_for_dates")))
				.andRespond(withSuccess("""
						{
						  "success": true,
						  "currency": "eur",
						  "data": [
						    {
						      "origin": "PAR",
						      "destination": "LIS",
						      "origin_airport": "ORY",
						      "destination_airport": "LIS",
						      "price": 78,
						      "airline": "TP",
						      "flight_number": "439",
						      "departure_at": "2027-01-15T08:15:00Z",
						      "return_at": "2027-01-20T16:40:00Z",
						      "transfers": 0,
						      "return_transfers": 0,
						      "duration_to": 145,
						      "duration_back": 150,
						      "expires_at": "2026-12-30T10:00:00Z"
						    }
						  ]
						}
						""", MediaType.APPLICATION_JSON));

		FlightSearchRequest request = new FlightSearchRequest(
				"PAR", "LIS", LocalDate.of(2027, 1, 15), LocalDate.of(2027, 1, 20),
				2, null, CabinClass.ECONOMY, null);

		List<FlightOffer> offers = adapter.searchFlights(request);

		assertThat(offers).hasSize(1);
		FlightOffer offer = offers.getFirst();
		assertThat(offer.provider()).isEqualTo("travelpayouts");
		assertThat(offer.airlineCode()).isEqualTo("TP");
		assertThat(offer.totalAmount()).isEqualByComparingTo(new BigDecimal("156.00"));
		assertThat(offer.slices()).hasSize(2);
		assertThat(offer.slices().getFirst().origin()).isEqualTo("ORY");
		server.verify();
	}

	@Test
	void failsExplicitlyWhenTokenIsMissing() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://api.travelpayouts.com");
		TravelpayoutsProperties props = new TravelpayoutsProperties(
				"https://api.travelpayouts.com", "", Duration.ofSeconds(3), Duration.ofSeconds(10));
		TravelpayoutsFlightAdapter adapter = new TravelpayoutsFlightAdapter(builder.build(), props);

		FlightSearchRequest request = new FlightSearchRequest(
				"PAR", "LIS", LocalDate.of(2027, 1, 15), null,
				1, null, CabinClass.ECONOMY, null);

		assertThatThrownBy(() -> adapter.searchFlights(request))
				.isInstanceOf(ExternalProviderException.class)
				.hasMessageContaining("TRAVELPAYOUTS_TOKEN");
	}

	@Test
	void fallsBackToMonthQueryWhenExactDatesHaveNoCachedOffers() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://api.travelpayouts.com");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		TravelpayoutsProperties props = new TravelpayoutsProperties(
				"https://api.travelpayouts.com", "test-token", Duration.ofSeconds(3), Duration.ofSeconds(10));
		TravelpayoutsFlightAdapter adapter = new TravelpayoutsFlightAdapter(builder.build(), props);

		server.expect(requestTo(org.hamcrest.Matchers.containsString("departure_at=2027-01-15")))
				.andRespond(withSuccess("""
						{"success": true, "currency": "eur", "data": []}
						""", MediaType.APPLICATION_JSON));
		server.expect(requestTo(org.hamcrest.Matchers.containsString("departure_at=2027-01&")))
				.andRespond(withSuccess("""
						{
						  "success": true,
						  "currency": "eur",
						  "data": [
						    {
						      "origin": "PAR",
						      "destination": "LIS",
						      "origin_airport": "BVA",
						      "destination_airport": "LIS",
						      "price": 32,
						      "airline": "FR",
						      "flight_number": "1084",
						      "departure_at": "2027-01-14T13:00:00Z",
						      "transfers": 0,
						      "duration_to": 155
						    }
						  ]
						}
						""", MediaType.APPLICATION_JSON));

		FlightSearchRequest request = new FlightSearchRequest(
				"PAR", "LIS", LocalDate.of(2027, 1, 15), null,
				1, null, CabinClass.ECONOMY, null);

		List<FlightOffer> offers = adapter.searchFlights(request);

		assertThat(offers).hasSize(1);
		assertThat(offers.getFirst().airlineCode()).isEqualTo("FR");
		assertThat(offers.getFirst().totalAmount()).isEqualByComparingTo(new BigDecimal("32.00"));
		server.verify();
	}
}
