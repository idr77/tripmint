package com.tripmint.client.duffel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tripmint.exception.ExternalProviderException;
import com.tripmint.model.AirportSuggestion;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class DuffelAirportAdapterTest {

	private MockRestServiceServer mockServer;
	private DuffelAirportAdapter adapter;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://api.duffel.com");
		mockServer = MockRestServiceServer.bindTo(builder).build();
		adapter = new DuffelAirportAdapter(builder.build());
	}

	@Test
	void mapsDuffelPlacesResponseAndFiltersMissingIataCode() {
		String json = """
				{
				  "data": [
				    {
				      "iata_code": "CDG",
				      "name": "Paris Charles de Gaulle",
				      "city_name": "Paris",
				      "iata_country_code": "FR"
				    },
				    {
				      "iata_code": null,
				      "name": "No Code Place",
				      "city_name": "Nowhere",
				      "iata_country_code": "FR"
				    }
				  ]
				}
				""";

		mockServer.expect(requestTo("https://api.duffel.com/places/suggestions?query=paris"))
				.andExpect(method(HttpMethod.GET))
				.andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

		List<AirportSuggestion> results = adapter.searchAirports("paris");

		assertThat(results).containsExactly(
				new AirportSuggestion("CDG", "Paris Charles de Gaulle", "Paris", "FR"));
		mockServer.verify();
	}

	@Test
	void throwsExternalProviderExceptionOnServerError() {
		mockServer.expect(requestTo("https://api.duffel.com/places/suggestions?query=paris"))
				.andExpect(method(HttpMethod.GET))
				.andRespond(withServerError());

		assertThatThrownBy(() -> adapter.searchAirports("paris"))
				.isInstanceOf(ExternalProviderException.class)
				.hasMessageContaining("500");
		mockServer.verify();
	}
}
