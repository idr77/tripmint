package com.tripmint.multimodal;

public record TransportSegment(
		String originCode,
		String destinationCode,
		String departureAt,
		String arrivalAt,
		int durationMinutes,
		String carrierName,
		String serviceNumber) {
}
