package com.tripmint.multimodal.overpass;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tripmint.multimodal.PriceType;
import com.tripmint.multimodal.StayOption;
import com.tripmint.multimodal.StayTier;
import com.tripmint.multimodal.StayType;
import com.tripmint.multimodal.TransportMode;
import com.tripmint.multimodal.TripCompareRequest;
import com.tripmint.multimodal.TripSortMode;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class OverpassStayAdapterTest {

	@Test
	void mapsRealHotelsFromOverpassWithEstimatedPrices() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://overpass-api.de/api/interpreter");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		OverpassProperties props = new OverpassProperties(
				"https://overpass-api.de/api/interpreter", "TripMint/1.0", Duration.ofSeconds(3), Duration.ofSeconds(10));
		OverpassStayAdapter adapter = new OverpassStayAdapter(builder.build(), props);

		server.expect(requestTo("https://overpass-api.de/api/interpreter"))
				.andRespond(withSuccess("""
						{
						  "elements": [
						    {
						      "type": "node",
						      "id": 101,
						      "lat": 51.51,
						      "lon": -0.15,
						      "tags": { "name": "DoubleTree Marble Arch", "stars": "4", "addr:street": "Bryanston Street" }
						    },
						    {
						      "type": "node",
						      "id": 102,
						      "lat": 51.52,
						      "lon": -0.13,
						      "tags": { "name": "St Pancras Renaissance", "addr:suburb": "Bloomsbury" }
						    }
						  ]
						}
						""", MediaType.APPLICATION_JSON));

		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 1, 15), LocalDate.of(2027, 1, 18), 2,
				List.of(TransportMode.FLIGHT), true, StayType.HOTEL, StayTier.STANDARD,
				null, TripSortMode.BALANCED, List.of());

		List<StayOption> options = adapter.listOptions(request, 3);

		assertThat(options).hasSize(2);
		assertThat(options.getFirst().propertyName()).isEqualTo("DoubleTree Marble Arch");
		assertThat(options.getFirst().category()).isEqualTo("Hôtel 4*");
		assertThat(options.getFirst().neighborhood()).isEqualTo("Bryanston Street");
		assertThat(options.getFirst().priceType()).isEqualTo(PriceType.ESTIMATED);
		assertThat(options.getFirst().bookingUrl()).contains("booking.com");
		server.verify();
	}

	@Test
	void fallsBackToStubStayOptionsWhenOverpassFails() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://overpass-api.de/api/interpreter");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		OverpassProperties props = new OverpassProperties(
				"https://overpass-api.de/api/interpreter", "TripMint/1.0", Duration.ofSeconds(3), Duration.ofSeconds(10));
		OverpassStayAdapter adapter = new OverpassStayAdapter(builder.build(), props);

		server.expect(requestTo("https://overpass-api.de/api/interpreter"))
				.andRespond(withServerError());

		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 1, 15), LocalDate.of(2027, 1, 18), 1,
				List.of(TransportMode.FLIGHT), true, StayType.HOTEL, StayTier.STANDARD,
				null, TripSortMode.BALANCED, List.of());

		List<StayOption> options = adapter.listOptions(request, 3);

		assertThat(options).hasSize(3);
		assertThat(options.getFirst().priceType()).isEqualTo(PriceType.DEMO);
		server.verify();
	}
}
