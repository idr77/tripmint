package com.tripmint.search;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record FlexibleSearchMeta(
		String origin,
		String destination,
		LocalDate windowStartDate,
		LocalDate windowEndDate,
		Integer stayDurationDays,
		int passengers,
		BigDecimal maxBudget,
		String provider,
		int evaluatedSlots,
		int returnedSlots,
		int filteredOutByBudget,
		int failedSlots,
		int cacheHits,
		BigDecimal cheapestAvailablePrice,
		LocalDate cheapestAvailableDepartureDate,
		String currency,
		Instant searchedAt) {
}
