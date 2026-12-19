package com.tripmint.pricing;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PriceTrendPoint(
		LocalDate date,
		BigDecimal minPrice,
		BigDecimal rollingAvg7d,
		BigDecimal deltaFromPrevious) {
}
