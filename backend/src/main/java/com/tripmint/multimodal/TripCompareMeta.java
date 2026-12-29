package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record TripCompareMeta(
		String origin,
		String destination,
		LocalDate departureDate,
		LocalDate returnDate,
		int nights,
		int passengers,
		BigDecimal maxBudget,
		TripSortMode sortBy,
		int totalResults,
		int filteredOutByBudget,
		List<String> degradedProviders,
		String dataSource,
		Instant checkedAt,
		List<String> originCodes) {

	public TripCompareMeta(
			String origin,
			String destination,
			LocalDate departureDate,
			LocalDate returnDate,
			int nights,
			int passengers,
			BigDecimal maxBudget,
			TripSortMode sortBy,
			int totalResults,
			int filteredOutByBudget,
			List<String> degradedProviders,
			String dataSource,
			Instant checkedAt) {
		this(
				origin,
				destination,
				departureDate,
				returnDate,
				nights,
				passengers,
				maxBudget,
				sortBy,
				totalResults,
				filteredOutByBudget,
				degradedProviders,
				dataSource,
				checkedAt,
				origin == null ? List.of() : List.of(origin));
	}

	public TripCompareMeta(
			String origin,
			String destination,
			LocalDate departureDate,
			LocalDate returnDate,
			int nights,
			int passengers,
			BigDecimal maxBudget,
			TripSortMode sortBy,
			int totalResults,
			int filteredOutByBudget,
			List<String> degradedProviders,
			String dataSource) {
		this(
				origin,
				destination,
				departureDate,
				returnDate,
				nights,
				passengers,
				maxBudget,
				sortBy,
				totalResults,
				filteredOutByBudget,
				degradedProviders,
				dataSource,
				Instant.now(),
				origin == null ? List.of() : List.of(origin));
	}
}
