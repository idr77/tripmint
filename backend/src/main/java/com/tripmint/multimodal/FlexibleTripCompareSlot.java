package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FlexibleTripCompareSlot(
		LocalDate departureDate,
		LocalDate returnDate,
		BigDecimal budgetDelta,
		int matchingOptionsCount,
		TripCompareOptionResponse bestOption) {
}
