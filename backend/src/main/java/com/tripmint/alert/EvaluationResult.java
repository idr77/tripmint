package com.tripmint.alert;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Result of a provider evaluation for one saved search during a scheduler cycle: the cheapest
 * observed offer and the trip dates it corresponds to. Produced by {@link PriceMonitoringScheduler}
 * (outside any transaction) and consumed by {@link AlertEvaluationService}.
 */
public record EvaluationResult(
		BigDecimal observedPrice,
		String currency,
		String airlineName,
		String provider,
		LocalDate departureDate,
		LocalDate returnDate) {
}
