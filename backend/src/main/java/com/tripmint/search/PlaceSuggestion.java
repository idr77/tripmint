package com.tripmint.search;

/**
 * Unified autocomplete suggestion across cities, airports, train stations and bus stations (US-T33).
 */
public record PlaceSuggestion(
		String code,
		String name,
		String cityName,
		String countryCode,
		PlaceType type) {
}
