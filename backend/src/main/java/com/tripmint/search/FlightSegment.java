package com.tripmint.search;

import java.time.LocalDateTime;

public record FlightSegment(
		String origin,
		String destination,
		LocalDateTime departureAt,
		LocalDateTime arrivalAt,
		int durationMinutes,
		String marketingCarrierCode,
		String marketingCarrierName,
		String operatingCarrierName,
		String flightNumber) {
}
