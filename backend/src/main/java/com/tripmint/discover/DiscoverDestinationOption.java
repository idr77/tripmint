package com.tripmint.discover;

import com.tripmint.multimodal.TransportMode;
import java.math.BigDecimal;

public record DiscoverDestinationOption(
		String destinationCode,
		String destinationName,
		String countryCode,
		TransportMode bestMode,
		String carrierName,
		BigDecimal totalTripPrice,
		BigDecimal transportPrice,
		BigDecimal stayPrice,
		String currency,
		int totalDurationMinutes,
		int stops,
		double estimatedCo2Kg,
		double score,
		String bookingUrl) {
}
