package com.tripmint.search.serpapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tripmint.common.CabinClass;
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

class SerpApiFlightAdapterTest {

	@Test
	void mapsGoogleFlightsLiveOffersFromSerpApi() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://serpapi.com");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		SerpApiProperties props = new SerpApiProperties(
				"https://serpapi.com", "demo-key", Duration.ofSeconds(3), Duration.ofSeconds(10));
		SerpApiFlightAdapter adapter = new SerpApiFlightAdapter(builder.build(), props);

		server.expect(requestTo(org.hamcrest.Matchers.containsString("engine=google_flights")))
				.andRespond(withSuccess("""
						{
						  "best_flights": [
						    {
						      "total_duration": 105,
						      "price": 84,
						      "flights": [
						        {
						          "departure_airport": { "name": "Beauvais", "id": "BVA", "time": "2027-01-11 08:20" },
						          "arrival_airport": { "name": "Barcelona", "id": "BCN", "time": "2027-01-11 10:05" },
						          "duration": 105,
						          "airline": "Ryanair",
						          "flight_number": "FR 3122"
						        }
						      ]
						    }
						  ]
						}
						""", MediaType.APPLICATION_JSON));

		FlightSearchRequest request = new FlightSearchRequest(
				"PAR", "BCN", LocalDate.of(2027, 1, 11), null,
				1, null, CabinClass.ECONOMY, null);

		List<FlightOffer> offers = adapter.searchFlights(request);

		assertThat(offers).hasSize(1);
		assertThat(offers.getFirst().provider()).isEqualTo("serpapi-google-flights");
		assertThat(offers.getFirst().airlineName()).isEqualTo("Ryanair");
		assertThat(offers.getFirst().totalAmount()).isEqualByComparingTo(new BigDecimal("84.00"));
		assertThat(offers.getFirst().slices().getFirst().origin()).isEqualTo("BVA");
		server.verify();
	}
}
