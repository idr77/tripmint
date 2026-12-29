package com.tripmint.search.travelpayouts;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

/**
 * Confined external DTOs for Travelpayouts Aviasales v3 /aviasales/v3/prices_for_dates.
 */
public final class TravelpayoutsDtos {

	private TravelpayoutsDtos() {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record PricesResponse(
			boolean success,
			String currency,
			List<FlightEntry> data,
			String error) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record FlightEntry(
			String origin,
			String destination,
			@JsonProperty("origin_airport") String originAirport,
			@JsonProperty("destination_airport") String destinationAirport,
			BigDecimal price,
			String airline,
			@JsonProperty("flight_number") String flightNumber,
			@JsonProperty("departure_at") String departureAt,
			@JsonProperty("return_at") String returnAt,
			Integer transfers,
			@JsonProperty("return_transfers") Integer returnTransfers,
			Integer duration,
			@JsonProperty("duration_to") Integer durationTo,
			@JsonProperty("duration_back") Integer durationBack,
			String link,
			@JsonProperty("expires_at") String expiresAt) {
	}
}
