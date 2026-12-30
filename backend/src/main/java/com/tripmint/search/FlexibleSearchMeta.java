package com.tripmint.search;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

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
		Instant searchedAt,
		List<String> originCodes) {

	public FlexibleSearchMeta(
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
		this(
				origin,
				destination,
				windowStartDate,
				windowEndDate,
				stayDurationDays,
				passengers,
				maxBudget,
				provider,
				evaluatedSlots,
				returnedSlots,
				filteredOutByBudget,
				failedSlots,
				cacheHits,
				cheapestAvailablePrice,
				cheapestAvailableDepartureDate,
				currency,
				searchedAt,
				origin == null ? List.of() : List.of(origin));
	}

	public FlexibleSearchMeta {
		originCodes = originCodes == null
				? (origin == null ? List.of() : List.of(origin))
				: List.copyOf(originCodes);
	}
}
