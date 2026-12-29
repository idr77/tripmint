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

class TransitousTrainAdapterTest {

	@Test
	void mapsRealTransitousItinerariesWithEstimatedPriceType() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://api.transitous.org/api/v1");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		TransitousProperties props = new TransitousProperties(
				"https://api.transitous.org/api/v1",
				"TripMint/1.0",
				Duration.ofSeconds(3),
				Duration.ofSeconds(10));
		TransitousTrainAdapter adapter = new TransitousTrainAdapter(builder.build(), props);

		server.expect(requestTo(org.hamcrest.Matchers.containsString("/plan?fromPlace=48.8443,2.3744&toPlace=51.5319,-0.1263")))
				.andExpect(header(HttpHeaders.USER_AGENT, "TripMint/1.0"))
				.andRespond(withSuccess("""
						{
						  "itineraries": [
						    {
						      "duration": 8400,
						      "transfers": 0,
						      "legs": [
						        {
						          "mode": "HIGHSPEED_RAIL",
						          "startTime": "2027-01-15T09:13:00Z",
						          "endTime": "2027-01-15T11:33:00Z",
						          "duration": 8400,
						          "from": { "name": "Paris Gare du Nord" },
						          "to": { "name": "London St Pancras" },
						          "agencyName": "Eurostar",
						          "routeShortName": "ES 9011"
						        }
						      ]
						    }
						  ]
						}
						""", MediaType.APPLICATION_JSON));

		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 1, 15), null, 1,
				List.of(TransportMode.TRAIN), false, StayType.HOTEL, StayTier.STANDARD,
				null, TripSortMode.BALANCED, List.of());

		List<TransportOption> options = adapter.search(request);

		assertThat(options).hasSize(1);
		TransportOption option = options.getFirst();
		assertThat(option.provider()).isEqualTo("transitous");
		assertThat(option.carrierName()).isEqualTo("Eurostar");
		assertThat(option.priceType()).isEqualTo(PriceType.ESTIMATED);
		assertThat(option.durationMinutes()).isEqualTo(140);
		assertThat(option.segments()).hasSize(1);
		assertThat(option.segments().getFirst().originCode()).isEqualTo("Paris Gare du Nord");
		server.verify();
	}

	@Test
	void returnsEmptyListForUnknownCoordinatesWithoutCallingApi() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://api.transitous.org/api/v1");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		TransitousProperties props = new TransitousProperties(
				"https://api.transitous.org/api/v1", "TripMint/1.0", Duration.ofSeconds(3), Duration.ofSeconds(10));
		TransitousTrainAdapter adapter = new TransitousTrainAdapter(builder.build(), props);

		TripCompareRequest request = new TripCompareRequest(
				"PVD", "RAI", LocalDate.of(2027, 1, 15), null, 1,
				List.of(TransportMode.TRAIN), false, StayType.HOTEL, StayTier.STANDARD,
				null, TripSortMode.BALANCED, List.of());

		assertThat(adapter.search(request)).isEmpty();
		server.verify();
	}
}
