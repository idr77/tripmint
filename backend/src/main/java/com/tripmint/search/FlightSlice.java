package com.tripmint.search;

import java.time.LocalDateTime;
import java.util.List;

public record FlightSlice(
		SliceDirection direction,
		String origin,
		String destination,
		LocalDateTime departureAt,
		LocalDateTime arrivalAt,
		int durationMinutes,
		int stops,
		List<FlightSegment> segments) {
}
