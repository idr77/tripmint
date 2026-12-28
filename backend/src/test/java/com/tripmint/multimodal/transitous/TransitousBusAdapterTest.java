package com.tripmint.multimodal.transitous;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tripmint.multimodal.PriceType;
import com.tripmint.multimodal.StayTier;
import com.tripmint.multimodal.StayType;
import com.tripmint.multimodal.TransportMode;
import com.tripmint.multimodal.TransportOption;
import com.tripmint.multimodal.TripCompareRequest;
import com.tripmint.multimodal.TripSortMode;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class TransitousBusAdapterTest {

	@Test
	void mapsRealTransitousCoachItinerariesWithEstimatedPriceType() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://api.transitous.org/api/v1");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		TransitousProperties props = new TransitousProperties(
				"https://api.transitous.org/api/v1",
				"TripMint/1.0",
				Duration.ofSeconds(3),
				Duration.ofSeconds(10));
		TransitousBusAdapter adapter = new TransitousBusAdapter(builder.build(), props);

		server.expect(requestTo(org.hamcrest.Matchers.containsString("transitModes=COACH,BUS")))
				.andExpect(header(HttpHeaders.USER_AGENT, "TripMint/1.0"))
				.andRespond(withSuccess("""
						{
						  "itineraries": [
						    {
						      "duration": 14400,
						      "transfers": 0,
						      "legs": [
						        {
						          "mode": "COACH",
						          "startTime": "2027-01-15T08:30:00Z",
						          "endTime": "2027-01-15T12:30:00Z",
						          "duration": 14400,
						          "from": { "name": "Paris Bercy Seine" },
						          "to": { "name": "Brussels North" },
						          "agencyName": "FlixBus",
						          "routeShortName": "N123"
						        }
						      ]
						    }
						  ]
						}
						""", MediaType.APPLICATION_JSON));

		TripCompareRequest request = new TripCompareRequest(
				"PAR", "BRU", LocalDate.of(2027, 1, 15), null, 1,
				List.of(TransportMode.BUS), false, StayType.HOTEL, StayTier.STANDARD,
				null, TripSortMode.BALANCED, List.of());

		List<TransportOption> options = adapter.search(request);

		assertThat(options).hasSize(1);
		TransportOption option = options.getFirst();
		assertThat(option.mode()).isEqualTo(TransportMode.BUS);
		assertThat(option.provider()).isEqualTo("transitous-bus");
		assertThat(option.carrierName()).isEqualTo("FlixBus");
		assertThat(option.priceType()).isEqualTo(PriceType.ESTIMATED);
		assertThat(option.durationMinutes()).isEqualTo(240);
		assertThat(option.segments().getFirst().originCode()).isEqualTo("Paris Bercy Seine");
		server.verify();
	}
}
