package com.tripmint.multimodal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class StubBusAndStayOptionsTest {

	@Test
	void returnsBusOptionsWithSegments() {
		StubBusProvider provider = new StubBusProvider();
		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), LocalDate.of(2027, 5, 14),
				1, List.of(TransportMode.BUS), false, null, TripSortMode.BALANCED);

		List<TransportOption> options = provider.search(request);
		assertThat(options).hasSize(2);
		assertThat(options).allMatch(opt -> opt.mode() == TransportMode.BUS);
		assertThat(options.getFirst().segments()).isNotEmpty();
	}

	@Test
	void adjustsStayPriceByTypeAndTier() {
		StubStayProvider stayProvider = new StubStayProvider();
		TripCompareRequest hostelReq = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), LocalDate.of(2027, 5, 14),
				1, List.of(TransportMode.BUS), true, StayType.HOSTEL, StayTier.BUDGET, null, TripSortMode.BALANCED);
		TripCompareRequest comfortHotelReq = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), LocalDate.of(2027, 5, 14),
				1, List.of(TransportMode.FLIGHT), true, StayType.HOTEL, StayTier.COMFORT, null, TripSortMode.BALANCED);

		StayEstimate hostel = stayProvider.estimate(hostelReq, 4).orElseThrow();
		StayEstimate comfortHotel = stayProvider.estimate(comfortHotelReq, 4).orElseThrow();
		assertThat(hostel.totalPrice()).isLessThan(comfortHotel.totalPrice());
		assertThat(hostel.category()).contains("Auberge");
		assertThat(comfortHotel.category()).contains("4*");
	}
}
