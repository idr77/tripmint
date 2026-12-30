package com.tripmint.discover;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DiscoverResponse(
		String origin,
		LocalDate departureDate,
		LocalDate returnDate,
		BigDecimal maxBudget,
		String currency,
		int evaluatedDestinations,
		int matchedDestinations,
		List<DiscoverDestinationOption> destinations) {
}
