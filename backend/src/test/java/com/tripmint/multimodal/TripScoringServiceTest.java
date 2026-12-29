package com.tripmint.multimodal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class TripScoringServiceTest {

	private final TripScoringService scoringService = new TripScoringService();

	@Test
	void handlesIdenticalPricesAndDurationsWithoutDivisionByZero() {
		var train = new TripScoringService.ScoredCandidate(
				new TrainTransportOption("t1", "stub-train", "Eurostar",
						new BigDecimal("100.00"), "EUR", 140, 0),
				null, null, new BigDecimal("100.00"));
		var flight = new TripScoringService.ScoredCandidate(
				new FlightTransportOption("f1", "stub", "Air France",
						new BigDecimal("100.00"), "EUR", 140, 1),
				null, null, new BigDecimal("100.00"));

		List<TripCompareOptionResponse> ranked = scoringService.scoreAndSort(
				List.of(flight, train), TripSortMode.BALANCED);

		assertThat(ranked).hasSize(2);
		assertThat(ranked.get(0).id()).isEqualTo("t1");
		assertThat(ranked.get(0).score()).isEqualTo(100.0);
		assertThat(ranked.get(1).id()).isEqualTo("f1");
		assertThat(ranked.get(1).score()).isEqualTo(90.0);
	}

	@Test
	void ranksByCheapestAndFastestModes() {
		var cheapSlow = new TripScoringService.ScoredCandidate(
				new TrainTransportOption("cheap", "stub-train", "Train Eco",
						new BigDecimal("80.00"), "EUR", 300, 1),
				null, null, new BigDecimal("80.00"));
		var priceyFast = new TripScoringService.ScoredCandidate(
				new FlightTransportOption("fast", "stub", "Air Fast",
						new BigDecimal("200.00"), "EUR", 90, 0),
				null, null, new BigDecimal("200.00"));

		List<TripCompareOptionResponse> cheapest = scoringService.scoreAndSort(
				List.of(cheapSlow, priceyFast), TripSortMode.CHEAPEST);
		assertThat(cheapest.get(0).id()).isEqualTo("cheap");
		assertThat(cheapest.get(0).score()).isEqualTo(100.0);

		List<TripCompareOptionResponse> fastest = scoringService.scoreAndSort(
				List.of(cheapSlow, priceyFast), TripSortMode.FASTEST);
		assertThat(fastest.get(0).id()).isEqualTo("fast");
		assertThat(fastest.get(0).score()).isEqualTo(100.0);
	}

	@Test
	void greenModeRanksTrainAheadOfFlightUsingCo2AndDoorToDoorTime() {
		var train = new TripScoringService.ScoredCandidate(
				new TrainTransportOption("train-eco", "stub-train", "Eurostar",
						new BigDecimal("115.00"), "EUR", 140, 0),
				null, null, null, new BigDecimal("115.00"), List.of(), "PAR", 1, false);
		var flight = new TripScoringService.ScoredCandidate(
				new FlightTransportOption("flight-fast", "stub", "Air Fast",
						new BigDecimal("95.00"), "EUR", 75, 0),
				null, null, null, new BigDecimal("95.00"), List.of(), "PAR", 1, false);

		List<TripCompareOptionResponse> green = scoringService.scoreAndSort(
				List.of(flight, train), TripSortMode.GREEN);

		assertThat(green).hasSize(2);
		assertThat(green.get(0).id()).isEqualTo("train-eco");
		assertThat(green.get(0).estimatedCo2Kg()).isEqualTo(2.1);
		assertThat(green.get(0).doorToDoorMinutes()).isEqualTo(180);
		assertThat(green.get(0).score()).isEqualTo(80.0);

		assertThat(green.get(1).id()).isEqualTo("flight-fast");
		assertThat(green.get(1).estimatedCo2Kg()).isEqualTo(225.0);
		assertThat(green.get(1).doorToDoorMinutes()).isEqualTo(225);
		assertThat(green.get(1).score()).isEqualTo(30.0);
	}
}
