package com.tripmint.client.duffel;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.tripmint.client.AirportProvider;
import com.tripmint.exception.ExternalProviderException;
import com.tripmint.exception.ProviderTimeoutException;
import com.tripmint.model.AirportSuggestion;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Duffel v2 adapter for {@link AirportProvider} using {@code GET /places/suggestions}.
 */
@Component
@ConditionalOnProperty(name = "tripmint.flight-provider.type", havingValue = "duffel")
public class DuffelAirportAdapter implements AirportProvider {

	private final RestClient restClient;

	public DuffelAirportAdapter(@Qualifier("duffelRestClient") RestClient restClient) {
		this.restClient = restClient;
	}

	@Override
	public List<AirportSuggestion> searchAirports(String query) {
		try {
			DuffelPlacesResponse response = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/places/suggestions")
							.queryParam("query", query)
							.build())
					.retrieve()
					.body(DuffelPlacesResponse.class);

			if (response == null || response.data() == null) {
				return List.of();
			}

			return response.data().stream()
					.filter(place -> place.iataCode() != null && !place.iataCode().isBlank())
					.map(place -> new AirportSuggestion(
							place.iataCode(),
							place.name() != null ? place.name() : place.iataCode(),
							place.cityName() != null ? place.cityName() : "",
							place.iataCountryCode() != null ? place.iataCountryCode() : ""))
					.limit(10)
					.toList();
		} catch (RestClientResponseException ex) {
			throw new ExternalProviderException(
					"Duffel places API error (%d)".formatted(ex.getStatusCode().value()), ex);
		} catch (ResourceAccessException ex) {
			if (isTimeout(ex)) {
				throw new ProviderTimeoutException("Duffel places API timed out", ex);
			}
			throw new ExternalProviderException("Duffel places API unreachable", ex);
		}
	}

	private boolean isTimeout(Throwable ex) {
		Throwable current = ex;
		while (current != null) {
			if (current instanceof SocketTimeoutException || current instanceof HttpTimeoutException) {
				return true;
			}
			current = current.getCause();
		}
		return false;
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record DuffelPlacesResponse(List<DuffelPlace> data) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record DuffelPlace(
			@JsonProperty("iata_code") String iataCode,
			String name,
			@JsonProperty("city_name") String cityName,
			@JsonProperty("iata_country_code") String iataCountryCode) {
	}
}
