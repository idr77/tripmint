package com.tripmint.multimodal;

import java.math.BigDecimal;

public record FlightTransportOption(
		String id,
		String provider,
		String carrierName,
		BigDecimal price,
		String currency,
		int durationMinutes,
		int stops) implements TransportOption {

	@Override
	public TransportMode mode() {
		return TransportMode.FLIGHT;
	}
}
