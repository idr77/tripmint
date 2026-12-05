package com.tripmint.client.duffel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tripmint.exception.ExternalProviderException;
import com.tripmint.exception.ProviderTimeoutException;
import com.tripmint.model.CabinClass;
import com.tripmint.model.FlightOffer;
import com.tripmint.model.FlightSearchRequest;
import java.math.BigDecimal;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class DuffelFlightAdapterHttpTest {

	private static final String EXPECTED_URL =
			"https://api.duffel.com/air/offer_requests?return_offers=true&supplier_timeout=10000";

	private MockRestServiceServer mockServer;
	private DuffelFlightAdapter adapter;

	@BeforeEach
	void setUp() {
		DuffelProperties properties = new DuffelProperties(
				"https://api.duffel.com",
				"duffel_test_secret",
				Duration.ofSeconds(3),
				Duration.ofSeconds(12),
				10_000);
		RestClient.Builder builder = DuffelClientConfig.configureBuilder(RestClient.builder(), properties);
		this.mockServer = MockRestServiceServer.bindTo(builder).build();
		this.adapter = new DuffelFlightAdapter(builder.build(), properties);
	}

	@Test
	void sendsRequiredDuffelV2HeadersAndParsesNominalResponse() {
		String responseJson = """
				{
				  "data": {
				    "id": "orq_00009htYpSCXrwaB9DnUm0",
				    "offers": [
				      {
				        "id": "off_00009htYpSCXrwaB9DnUm0",
				        "total_amount": "142.50",
				        "total_currency": "EUR",
				        "expires_at": "2026-11-26T16:00:00Z",
				        "owner": {
				          "iata_code": "ZZ",
				          "name": "Duffel Airways"
				        },
				        "slices": [
				          {
				            "origin": { "iata_code": "CDG" },
				            "destination": { "iata_code": "LIS" },
				            "duration": "PT2H35M",
				            "segments": [
				              {
				                "origin": { "iata_code": "CDG" },
				                "destination": { "iata_code": "LIS" },
				                "departing_at": "2026-12-15T08:15:00",
				                "arriving_at": "2026-12-15T09:50:00",
				                "duration": "PT2H35M",
				                "marketing_carrier": { "iata_code": "ZZ", "name": "Duffel Airways" },
				                "marketing_carrier_flight_number": "104",
				                "operating_carrier": { "iata_code": "ZZ", "name": "Duffel Airways" }
				              }
				            ]
				          }
				        ]
				      }
				    ]
				  }
				}
				""";

		mockServer.expect(requestTo(EXPECTED_URL))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header("Duffel-Version", "v2"))
				.andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer duffel_test_secret"))
				.andExpect(jsonPath("$.data.slices.length()").value(2))
				.andExpect(jsonPath("$.data.slices[0].origin").value("CDG"))
				.andExpect(jsonPath("$.data.slices[0].destination").value("LIS"))
				.andExpect(jsonPath("$.data.slices[1].origin").value("LIS"))
				.andExpect(jsonPath("$.data.slices[1].destination").value("CDG"))
				.andExpect(jsonPath("$.data.passengers.length()").value(2))
				.andExpect(jsonPath("$.data.cabin_class").value("business"))
				.andExpect(jsonPath("$.data.max_connections").value(1))
				.andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

		FlightSearchRequest request = new FlightSearchRequest(
				"cdg", "lis",
				LocalDate.of(2026, 12, 15),
				LocalDate.of(2026, 12, 20),
				2,
				new BigDecimal("300.00"),
				CabinClass.BUSINESS,
				1);

		List<FlightOffer> offers = adapter.searchFlights(request);

		mockServer.verify();
		assertThat(offers).hasSize(1);
		assertThat(offers.getFirst().id()).isEqualTo("off_00009htYpSCXrwaB9DnUm0");
		assertThat(offers.getFirst().totalAmount()).isEqualByComparingTo(new BigDecimal("142.50"));
		assertThat(offers.getFirst().slices().getFirst().segments().getFirst().flightNumber()).isEqualTo("ZZ104");
	}

	@Test
	void maps401And500ResponsesToExternalProviderException() {
		mockServer.expect(requestTo(EXPECTED_URL))
				.andRespond(withStatus(HttpStatus.UNAUTHORIZED));

		assertThatThrownBy(() -> adapter.searchFlights(sampleRequest()))
				.isInstanceOf(ExternalProviderException.class)
				.hasMessageContaining("401");

		mockServer.verify();
	}

	@Test
	void maps422UnprocessableResponseToExternalProviderException() {
		mockServer.expect(requestTo(EXPECTED_URL))
				.andRespond(withStatus(HttpStatus.UNPROCESSABLE_CONTENT));

		assertThatThrownBy(() -> adapter.searchFlights(sampleRequest()))
				.isInstanceOf(ExternalProviderException.class)
				.hasMessageContaining("422");

		mockServer.verify();
	}

	@Test
	void maps504ResponseToProviderTimeoutException() {
		mockServer.expect(requestTo(EXPECTED_URL))
				.andRespond(withStatus(HttpStatus.GATEWAY_TIMEOUT));

		assertThatThrownBy(() -> adapter.searchFlights(sampleRequest()))
				.isInstanceOf(ProviderTimeoutException.class)
				.hasMessageContaining("504");

		mockServer.verify();
	}

	@Test
	void mapsSocketTimeoutExceptionToProviderTimeoutException() {
		mockServer.expect(requestTo(EXPECTED_URL))
				.andRespond(request -> {
					throw new ResourceAccessException("Read timed out", new SocketTimeoutException("Read timed out"));
				});

		assertThatThrownBy(() -> adapter.searchFlights(sampleRequest()))
				.isInstanceOf(ProviderTimeoutException.class)
				.hasMessageContaining("Timed out");

		mockServer.verify();
	}

	private FlightSearchRequest sampleRequest() {
		return new FlightSearchRequest(
				"CDG", "LIS",
				LocalDate.of(2026, 12, 15),
				null,
				1,
				null,
				CabinClass.ECONOMY,
				null);
	}
}
