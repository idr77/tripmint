package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

/**
 * Estimates indicative CO2 emissions (ADEME factors) and door-to-door travel times
 * for multimodal options without requiring external API calls (US-F34 / US-T43).
 */
@Component
public class TripMetricsEstimator {

	private static final double MIN_HOURS = 0.25;
	private static final double FLIGHT_KG_PER_HOUR = 180.0;
	private static final double FLIGHT_MIN_KG = 30.0;
	private static final double FLIGHT_STOP_SURCHARGE = 0.15;
	private static final double TRAIN_KG_PER_HOUR = 0.9;
	private static final double TRAIN_MIN_KG = 1.0;
	private static final double BUS_KG_PER_HOUR = 2.4;
	private static final double BUS_MIN_KG = 2.0;

	private static final int FLIGHT_ONE_WAY_BUFFER_MINUTES = 150;
	private static final int TRAIN_ONE_WAY_BUFFER_MINUTES = 40;
	private static final int BUS_ONE_WAY_BUFFER_MINUTES = 45;

	public double estimateCo2Kg(TransportMode mode, int durationMinutes, int stops, int passengers) {
		double hours = Math.max(MIN_HOURS, Math.max(0, durationMinutes) / 60.0);
		int pax = Math.max(1, passengers);
		int effectiveStops = Math.max(0, stops);
		double perPassenger = switch (mode) {
			case FLIGHT -> Math.max(FLIGHT_MIN_KG, hours * FLIGHT_KG_PER_HOUR)
					* (1.0 + FLIGHT_STOP_SURCHARGE * effectiveStops);
			case TRAIN -> Math.max(TRAIN_MIN_KG, hours * TRAIN_KG_PER_HOUR);
			case BUS -> Math.max(BUS_MIN_KG, hours * BUS_KG_PER_HOUR);
		};
		return BigDecimal.valueOf(perPassenger * pax)
				.setScale(1, RoundingMode.HALF_UP)
				.doubleValue();
	}

	public int estimateDoorToDoorMinutes(TransportMode mode, int durationMinutes, boolean roundTrip) {
		int oneWayBuffer = switch (mode) {
			case FLIGHT -> FLIGHT_ONE_WAY_BUFFER_MINUTES;
			case TRAIN -> TRAIN_ONE_WAY_BUFFER_MINUTES;
			case BUS -> BUS_ONE_WAY_BUFFER_MINUTES;
		};
		int multiplier = roundTrip ? 2 : 1;
		return Math.max(0, durationMinutes) + oneWayBuffer * multiplier;
	}
}
