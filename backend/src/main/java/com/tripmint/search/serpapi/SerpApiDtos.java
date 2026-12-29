package com.tripmint.search.serpapi;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

/**
 * Confined external DTOs for SerpAPI engine=google_flights JSON responses.
 */
public final class SerpApiDtos {

	private SerpApiDtos() {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record GoogleFlightsResponse(
			@JsonProperty("search_metadata") SearchMetadata searchMetadata,
			@JsonProperty("best_flights") List<FlightGroup> bestFlights,
			@JsonProperty("other_flights") List<FlightGroup> otherFlights,
			String error) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record SearchMetadata(
			@JsonProperty("google_flights_url") String googleFlightsUrl) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record FlightGroup(
			List<FlightLeg> flights,
			@JsonProperty("total_duration") Integer totalDuration,
			BigDecimal price) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record FlightLeg(
			@JsonProperty("departure_airport") AirportTime departureAirport,
			@JsonProperty("arrival_airport") AirportTime arrivalAirport,
			Integer duration,
			String airline,
			@JsonProperty("flight_number") String flightNumber) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record AirportTime(
			String name,
			String id,
			String time) {
	}
}
