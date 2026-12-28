package com.tripmint.multimodal.navitia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tripmint.common.ExternalProviderException;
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

class NavitiaTrainAdapterTest {

	private static final TripCompareRequest REQUEST = new TripCompareRequest(
			"PAR",
			"LYS",
			LocalDate.of(2027, 6, 15),
			LocalDate.of(2027, 6, 18),
			2,
			List.of(TransportMode.TRAIN),
			false,
			StayType.HOTEL,
			StayTier.STANDARD,
			null,
			TripSortMode.BALANCED);

	@Test
	void mapsNavitiaJourneysToEstimatedTrainOptions() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://api.sncf.com/v1");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		NavitiaProperties props = new NavitiaProperties(
				"https://api.sncf.com/v1",
				"test-navitia-key",
				Duration.ofSeconds(2),
				Duration.ofSeconds(5));
		NavitiaTrainAdapter adapter = new NavitiaTrainAdapter(builder.build(), props);

		String json = """
				{
				  "journeys": [
				    {
				      "duration": 7200,
				      "nb_transfers": 0,
				      "departure_date_time": "20270615T081000",
				      "arrival_date_time": "20270615T101000",
				      "sections": [
				        {
				          "type": "public_transport",
				          "duration": 7200,
				          "departure_date_time": "20270615T081000",
				          "arrival_date_time": "20270615T101000",
				          "from": { "name": "Paris Gare de Lyon" },
				          "to": { "name": "Lyon Part Dieu" },
				          "display_informations": {
				            "commercial_mode": "TGV INOUI",
				            "headsign": "6605",
				            "network": "SNCF"
				          }
				        }
				      ]
				    }
				  ]
				}
				""";

		server.expect(requestTo(org.hamcrest.Matchers.containsString("/coverage/sncf/journeys")))
				.andExpect(header(HttpHeaders.AUTHORIZATION, org.hamcrest.Matchers.startsWith("Basic ")))
				.andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

		List<TransportOption> options = adapter.search(REQUEST);

		assertThat(options).hasSize(1);
		TransportOption option = options.getFirst();
		assertThat(option.mode()).isEqualTo(TransportMode.TRAIN);
		assertThat(option.provider()).isEqualTo("navitia-sncf");
		assertThat(option.carrierName()).isEqualTo("TGV INOUI");
		assertThat(option.priceType()).isEqualTo(PriceType.ESTIMATED);
		assertThat(option.durationMinutes()).isEqualTo(240); // round-trip 120 * 2
		assertThat(option.stops()).isZero();
		assertThat(option.segments()).hasSize(1);
		assertThat(option.segments().getFirst().originCode()).isEqualTo("Paris Gare de Lyon");
		assertThat(option.segments().getFirst().destinationCode()).isEqualTo("Lyon Part Dieu");
		assertThat(option.segments().getFirst().serviceNumber()).isEqualTo("6605");
		assertThat(option.segments().getFirst().departureAt()).isEqualTo("2027-06-15T08:10");
		server.verify();
	}

	@Test
	void throwsExternalProviderExceptionWhenApiKeyMissing() {
		NavitiaProperties props = new NavitiaProperties(
				"https://api.sncf.com/v1", "", Duration.ofSeconds(2), Duration.ofSeconds(5));
		NavitiaTrainAdapter adapter = new NavitiaTrainAdapter(RestClient.create(), props);

		assertThatThrownBy(() -> adapter.search(REQUEST))
				.isInstanceOf(ExternalProviderException.class)
				.hasMessageContaining("NAVITIA_API_KEY");
	}

	@Test
	void translatesHttp5xxToExternalProviderException() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://api.sncf.com/v1");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		NavitiaProperties props = new NavitiaProperties(
				"https://api.sncf.com/v1", "test-key", Duration.ofSeconds(2), Duration.ofSeconds(5));
		NavitiaTrainAdapter adapter = new NavitiaTrainAdapter(builder.build(), props);

		server.expect(requestTo(org.hamcrest.Matchers.containsString("/coverage/sncf/journeys")))
				.andRespond(withServerError());

		assertThatThrownBy(() -> adapter.search(REQUEST))
				.isInstanceOf(ExternalProviderException.class)
				.hasMessageContaining("HTTP 500");
		server.verify();
	}
}
