package com.tripmint.multimodal;

import java.math.BigDecimal;

public record TripCompareOptionResponse(
		String id,
		TransportMode mode,
		String provider,
		String carrierName,
		BigDecimal transportPrice,
		BigDecimal stayPrice,
		String stayLabel,
		BigDecimal totalTripPrice,
		String currency,
		int totalDurationMinutes,
		int stops,
		double score) {
}
