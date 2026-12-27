package com.tripmint.search;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FlexibleDateSlotOffer(
		LocalDate departureDate,
		LocalDate returnDate,
		BigDecimal budgetDelta,
		int matchingOffersCount,
		FlightOffer bestOffer) {
}
