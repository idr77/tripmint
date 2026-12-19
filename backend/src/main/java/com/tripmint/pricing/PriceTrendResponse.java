package com.tripmint.pricing;

import com.tripmint.common.CabinClass;
import java.math.BigDecimal;
import java.util.List;

public record PriceTrendResponse(
		String origin,
		String destination,
		CabinClass cabinClass,
		String currency,
		int windowDays,
		int sampleCount,
		BigDecimal avgPrice,
		BigDecimal minPrice,
		BigDecimal maxPrice,
		BigDecimal rollingAvg7d,
		BigDecimal currentPrice,
		BigDecimal deltaFromAvg,
		BigDecimal deltaPercent,
		PriceVerdict verdict,
		List<PriceTrendPoint> points) {

	public PriceTrendResponse {
		points = points == null ? List.of() : List.copyOf(points);
	}
}
