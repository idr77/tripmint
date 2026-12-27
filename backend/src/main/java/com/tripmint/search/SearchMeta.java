package com.tripmint.search;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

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
		Instant searchedAt) {
}
