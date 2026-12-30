package com.tripmint.search;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record SearchMeta(
		String origin,
		String destination,
		LocalDate departureDate,
		LocalDate returnDate,
		int passengers,
		BigDecimal maxBudget,
		String provider,
		int totalReturned,
		int filteredOutByBudget,
		BigDecimal cheapestAvailablePrice,
		String currency,
		Instant searchedAt,
		List<String> originCodes) {

	public SearchMeta(
			String origin,
			String destination,
			LocalDate departureDate,
			LocalDate returnDate,
			int passengers,
			BigDecimal maxBudget,
			String provider,
			int totalReturned,
			int filteredOutByBudget,
			BigDecimal cheapestAvailablePrice,
			String currency,
			Instant searchedAt) {
		this(
				origin,
				destination,
				departureDate,
				returnDate,
				passengers,
				maxBudget,
				provider,
				totalReturned,
				filteredOutByBudget,
				cheapestAvailablePrice,
				currency,
				searchedAt,
				origin == null ? List.of() : List.of(origin));
	}

	public SearchMeta {
		originCodes = originCodes == null
				? (origin == null ? List.of() : List.of(origin))
				: List.copyOf(originCodes);
	}
}
