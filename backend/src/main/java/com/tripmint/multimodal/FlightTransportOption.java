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
		List<TransportSegment> segments,
		PriceType priceType,
		String bookingUrl) implements TransportOption {

	public FlightTransportOption(
			String id,
			String provider,
			String carrierName,
			BigDecimal price,
			String currency,
			int durationMinutes,
			int stops) {
		this(id, provider, carrierName, price, currency, durationMinutes, stops, List.of(), PriceType.DEMO, null);
	}

	public FlightTransportOption(
			String id,
			String provider,
			String carrierName,
			BigDecimal price,
			String currency,
			int durationMinutes,
			int stops,
			List<TransportSegment> segments) {
		this(id, provider, carrierName, price, currency, durationMinutes, stops, segments, PriceType.DEMO, null);
	}

	public FlightTransportOption(
			String id,
			String provider,
			String carrierName,
			BigDecimal price,
			String currency,
			int durationMinutes,
			int stops,
			List<TransportSegment> segments,
			PriceType priceType) {
		this(id, provider, carrierName, price, currency, durationMinutes, stops, segments, priceType, null);
	}

	public FlightTransportOption {
		segments = segments == null ? List.of() : List.copyOf(segments);
		priceType = priceType == null ? PriceType.DEMO : priceType;
	}

	@Override
	public TransportMode mode() {
		return TransportMode.FLIGHT;
	}
}
