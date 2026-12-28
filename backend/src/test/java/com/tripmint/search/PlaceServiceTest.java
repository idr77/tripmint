package com.tripmint.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class PlaceServiceTest {

	@Test
	void mergesAirportsCitiesAndTrainBusStationsForParisAndGeneva() {
		PlaceService service = new PlaceService(new StubAirportProvider());

		List<PlaceSuggestion> paris = service.searchPlaces("Paris");
		assertThat(paris).anyMatch(p -> p.type() == PlaceType.CITY && p.code().equals("PAR"));
		assertThat(paris).anyMatch(p -> p.type() == PlaceType.AIRPORT && p.code().equals("CDG"));
		assertThat(paris).anyMatch(p -> p.type() == PlaceType.TRAIN_STATION && p.name().contains("Gare de Lyon"));
		assertThat(paris).anyMatch(p -> p.type() == PlaceType.BUS_STATION && p.name().contains("Bercy"));

		List<PlaceSuggestion> geneva = service.searchPlaces("GVA");
		assertThat(geneva).anyMatch(p -> p.code().equals("GVA") && p.type() == PlaceType.TRAIN_STATION);
		assertThat(geneva).anyMatch(p -> p.code().equals("GVA") && p.type() == PlaceType.AIRPORT);
	}

	@Test
	void returnsEmptyListForShortOrBlankQueries() {
		PlaceService service = new PlaceService(new StubAirportProvider());

		assertThat(service.searchPlaces("")).isEmpty();
		assertThat(service.searchPlaces("P")).isEmpty();
		assertThat(service.searchPlaces("   ")).isEmpty();
	}
}
