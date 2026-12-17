package com.tripmint.search;

/**
 * Airport or city suggestion returned by the airport autocomplete API.
 */
public record AirportSuggestion(
		String iataCode,
		String name,
		String cityName,
		String countryCode) {
}
