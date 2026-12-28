package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.util.List;

/**
 * Sealed hierarchy representing transport options compared in EPIC-F4 / EPIC-F5.
 * Enables exhaustive pattern-matching switch expressions across modes.
 */
public sealed interface TransportOption permits FlightTransportOption, TrainTransportOption, BusTransportOption {

	String id();

	TransportMode mode();

	String provider();

	String carrierName();

	BigDecimal price();

	String currency();

	int durationMinutes();

	int stops();

	default List<TransportSegment> segments() {
		return List.of();
	}

	default PriceType priceType() {
		return PriceType.DEMO;
	}
}
