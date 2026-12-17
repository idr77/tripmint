package com.tripmint.search;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record FlightOffer(
		String id,
		String provider,
		BigDecimal totalAmount,
		String currency,
		String airlineCode,
		String airlineName,
		Instant expiresAt,
		List<FlightSlice> slices) {

	public int totalDurationMinutes() {
		return slices.stream().mapToInt(FlightSlice::durationMinutes).sum();
	}

	public int maxStopsAcrossSlices() {
		return slices.stream().mapToInt(FlightSlice::stops).max().orElse(0);
	}
}
