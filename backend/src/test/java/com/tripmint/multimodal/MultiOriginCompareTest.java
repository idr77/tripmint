package com.tripmint.multimodal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class MultiOriginCompareTest {

	@Test
	void comparesMultipleOriginsAndTagsEachOptionWithOriginCode() {
		TripCompareService service = new TripCompareService(
				List.of(new StubTrainProvider(), new StubBusProvider()),
				new StubStayProvider(),
				new TripScoringService());

		TripCompareRequest request = new TripCompareRequest(
				"LYS",
				"LON",
				LocalDate.of(2027, 6, 10),
				LocalDate.of(2027, 6, 13),
				1,
				List.of(TransportMode.TRAIN, TransportMode.BUS),
				false,
				StayType.HOTEL,
				StayTier.STANDARD,
				null,
				TripSortMode.BALANCED,
				List.of("gva", "LYS", "LON", " invalid "));

		TripCompareResponse response = service.compare(request);

		assertThat(response.meta().originCodes()).containsExactly("LYS", "GVA");
		assertThat(response.options()).isNotEmpty();
		assertThat(response.options())
				.extracting(TripCompareOptionResponse::originCode)
				.contains("LYS", "GVA");
	}
}
