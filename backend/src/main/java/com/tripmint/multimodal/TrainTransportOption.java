package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.util.List;

public record TrainTransportOption(
		String id,
		String provider,
		String carrierName,
		BigDecimal price,
		String currency,
		int durationMinutes,
		int stops,
		List<TransportSegment> segments,
		PriceType priceType) implements TransportOption {

	public TrainTransportOption(
			String id,
			String provider,
			String carrierName,
			BigDecimal price,
			String currency,
			int durationMinutes,
			int stops) {
		this(id, provider, carrierName, price, currency, durationMinutes, stops, List.of(), PriceType.DEMO);
	}

	public TrainTransportOption(
			String id,
			String provider,
			String carrierName,
			BigDecimal price,
			String currency,
			int durationMinutes,
			int stops,
			List<TransportSegment> segments) {
		this(id, provider, carrierName, price, currency, durationMinutes, stops, segments, PriceType.DEMO);
	}

	public TrainTransportOption {
		segments = segments == null ? List.of() : List.copyOf(segments);
		priceType = priceType == null ? PriceType.DEMO : priceType;
	}

	@Override
	public TransportMode mode() {
		return TransportMode.TRAIN;
	}

	@Override
	public PriceType priceType() {
		return priceType;
	}
}
