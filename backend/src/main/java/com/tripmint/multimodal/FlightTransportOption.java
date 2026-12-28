package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.util.List;

public record FlightTransportOption(
		String id,
		String provider,
		String carrierName,
		BigDecimal price,
		String currency,
		int durationMinutes,
		int stops,
		List<TransportSegment> segments) implements TransportOption {

	public FlightTransportOption(
			String id,
			String provider,
			String carrierName,
			BigDecimal price,
			String currency,
			int durationMinutes,
			int stops) {
		this(id, provider, carrierName, price, currency, durationMinutes, stops, List.of());
	}

	public FlightTransportOption {
		segments = segments == null ? List.of() : List.copyOf(segments);
	}

	@Override
	public TransportMode mode() {
		return TransportMode.FLIGHT;
	}
}
