package com.tripmint.multimodal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TripMetricsEstimatorTest {

	private final TripMetricsEstimator estimator = new TripMetricsEstimator();

	@Test
	void estimatesCo2WithFlightGreaterThanBusGreaterThanTrain() {
		double flight = estimator.estimateCo2Kg(TransportMode.FLIGHT, 120, 0, 1);
		double bus = estimator.estimateCo2Kg(TransportMode.BUS, 120, 0, 1);
		double train = estimator.estimateCo2Kg(TransportMode.TRAIN, 120, 0, 1);

		assertThat(flight).isGreaterThan(bus);
		assertThat(bus).isGreaterThan(train);
		assertThat(flight).isEqualTo(360.0);
		assertThat(bus).isEqualTo(4.8);
		assertThat(train).isEqualTo(1.8);
	}

	@Test
	void appliesStopSurchargeForFlightsAndScalesByPassengers() {
		double directOnePax = estimator.estimateCo2Kg(TransportMode.FLIGHT, 120, 0, 1);
		double oneStopOnePax = estimator.estimateCo2Kg(TransportMode.FLIGHT, 120, 1, 1);
		double oneStopTwoPax = estimator.estimateCo2Kg(TransportMode.FLIGHT, 120, 1, 2);

		assertThat(oneStopOnePax).isEqualTo(414.0);
		assertThat(oneStopOnePax).isGreaterThan(directOnePax);
		assertThat(oneStopTwoPax).isEqualTo(828.0);
	}

	@Test
	void enforcesMinimumCo2FloorsForShortTrips() {
		assertThat(estimator.estimateCo2Kg(TransportMode.FLIGHT, 5, 0, 1)).isEqualTo(45.0);
		assertThat(estimator.estimateCo2Kg(TransportMode.TRAIN, 5, 0, 1)).isEqualTo(1.0);
		assertThat(estimator.estimateCo2Kg(TransportMode.BUS, 5, 0, 1)).isEqualTo(2.0);
	}

	@Test
	void estimatesDoorToDoorMinutesForOneWayAndRoundTrip() {
		assertThat(estimator.estimateDoorToDoorMinutes(TransportMode.FLIGHT, 90, false)).isEqualTo(240);
		assertThat(estimator.estimateDoorToDoorMinutes(TransportMode.FLIGHT, 180, true)).isEqualTo(480);
		assertThat(estimator.estimateDoorToDoorMinutes(TransportMode.TRAIN, 140, false)).isEqualTo(180);
		assertThat(estimator.estimateDoorToDoorMinutes(TransportMode.TRAIN, 280, true)).isEqualTo(360);
		assertThat(estimator.estimateDoorToDoorMinutes(TransportMode.BUS, 200, false)).isEqualTo(245);
		assertThat(estimator.estimateDoorToDoorMinutes(TransportMode.BUS, 400, true)).isEqualTo(490);
	}
}
