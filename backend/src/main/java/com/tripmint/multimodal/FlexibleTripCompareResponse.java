package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record FlexibleTripCompareResponse(
		FlexibleTripCompareMeta meta,
		List<FlexibleTripCompareSlot> slots) {

	public record FlexibleTripCompareMeta(
			String origin,
			String destination,
			LocalDate windowStartDate,
			LocalDate windowEndDate,
			Integer stayDurationDays,
			int passengers,
			BigDecimal maxBudget,
			List<TransportMode> includeModes,
			TripSortMode sortBy,
			int evaluatedSlots,
			int returnedSlots,
			int filteredOutByBudget,
			int failedSlots,
			String currency,
			String dataSource,
			Instant checkedAt,
			List<String> originCodes) {
	}
}
