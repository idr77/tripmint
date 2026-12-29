package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.util.List;

public record TripCompareOptionResponse(
		String id,
		TransportMode mode,
		String provider,
		String carrierName,
		BigDecimal transportPrice,
		BigDecimal stayPrice,
		String stayLabel,
		StayEstimate stayDetails,
		BigDecimal totalTripPrice,
		String currency,
		int totalDurationMinutes,
		int stops,
		double score,
		List<TransportSegment> segments,
		List<BookingLink> bookingLinks) {
}
