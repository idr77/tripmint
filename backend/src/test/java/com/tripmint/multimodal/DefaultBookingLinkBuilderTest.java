package com.tripmint.multimodal;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class DefaultBookingLinkBuilderTest {

	private final DefaultBookingLinkBuilder builder = new DefaultBookingLinkBuilder();

	@Test
	void buildsFlightAndStayBookingLinks() {
		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), LocalDate.of(2027, 5, 14),
				2, List.of(TransportMode.FLIGHT), true, null, TripSortMode.BALANCED);
		FlightTransportOption flight = new FlightTransportOption(
				"f1", "stub", "Air Test", new BigDecimal("180.00"), "EUR", 90, 0);
		StayEstimate stay = new StayEstimate("Hôtel (4 nuits)", 4, new BigDecimal("380.00"), "EUR");

		List<BookingLink> links = builder.buildLinks(request, flight, Optional.of(stay));
		assertThat(links).hasSize(2);
		assertThat(links.get(0).partner()).isEqualTo("Google Flights");
		assertThat(links.get(0).url()).contains("google.com/travel/flights");
		assertThat(links.get(1).partner()).isEqualTo("Booking.com");
		assertThat(links.get(1).url()).contains("booking.com/searchresults.html");
	}

	@Test
	void buildsTrainBookingLinkWithoutStay() {
		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), null,
				1, List.of(TransportMode.TRAIN), false, null, TripSortMode.BALANCED);
		TrainTransportOption train = new TrainTransportOption(
				"t1", "stub-train", "Eurostar", new BigDecimal("59.00"), "EUR", 140, 0);

		List<BookingLink> links = builder.buildLinks(request, train, Optional.empty());
		assertThat(links).hasSize(1);
		assertThat(links.get(0).partner()).isEqualTo("Trainline");
		assertThat(links.get(0).url()).contains("thetrainline.com");
	}

	@Test
	void buildsBusBookingLink() {
		TripCompareRequest request = new TripCompareRequest(
				"PAR", "LON", LocalDate.of(2027, 5, 10), null,
				1, List.of(TransportMode.BUS), false, null, TripSortMode.BALANCED);
		BusTransportOption bus = new BusTransportOption(
				"b1", "stub-bus", "FlixBus", new BigDecimal("29.00"), "EUR", 470, 0);

		List<BookingLink> links = builder.buildLinks(request, bus, Optional.empty());
		assertThat(links).hasSize(1);
		assertThat(links.get(0).partner()).isEqualTo("Omio");
		assertThat(links.get(0).url()).contains("omio.fr");
	}
}
