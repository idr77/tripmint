package com.tripmint.multimodal;

import java.math.BigDecimal;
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
		String dataSource) {
}
