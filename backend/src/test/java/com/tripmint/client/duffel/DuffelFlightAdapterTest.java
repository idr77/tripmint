package com.tripmint.client.duffel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tripmint.exception.ExternalProviderException;
import com.tripmint.model.FlightOffer;
import com.tripmint.model.SliceDirection;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class DuffelFlightAdapterTest {

	private final DuffelFlightAdapter adapter = new DuffelFlightAdapter(
			RestClient.builder().build(),
			new DuffelProperties("https://api.duffel.com", "duffel_test_token", Duration.ofSeconds(3), Duration.ofSeconds(12), 10_000));

	@Test
	void mapsRoundTripOfferWithStopsAndFallbacksCorrectly() {
		DuffelOfferResponsePayload.Segment outboundSeg1 = new DuffelOfferResponsePayload.Segment(
				new DuffelOfferResponsePayload.Place("CDG", "Charles de Gaulle"),
				new DuffelOfferResponsePayload.Place("MAD", "Madrid"),
				"2026-12-15T08:15:00",
				"2026-12-15T10:15:00",
				"PT2H",
				new DuffelOfferResponsePayload.Carrier("ZZ", "Duffel Airways"),
				"104",
				null);
		DuffelOfferResponsePayload.Segment outboundSeg2 = new DuffelOfferResponsePayload.Segment(
				new DuffelOfferResponsePayload.Place("MAD", "Madrid"),
				new DuffelOfferResponsePayload.Place("LIS", "Lisbon"),
				"2026-12-15T11:10:00",
				"2026-12-15T11:30:00",
				"PT1H20M",
				new DuffelOfferResponsePayload.Carrier("ZZ", "Duffel Airways"),
				"ZZ208",
				new DuffelOfferResponsePayload.Carrier("IB", "Iberia Express"));
		DuffelOfferResponsePayload.Slice outboundSlice = new DuffelOfferResponsePayload.Slice(
				new DuffelOfferResponsePayload.Place("CDG", "Charles de Gaulle"),
				new DuffelOfferResponsePayload.Place("LIS", "Lisbon"),
				"PT4H15M",
				List.of(outboundSeg1, outboundSeg2));

		DuffelOfferResponsePayload.Segment inboundSeg = new DuffelOfferResponsePayload.Segment(
				new DuffelOfferResponsePayload.Place("LIS", "Lisbon"),
				new DuffelOfferResponsePayload.Place("CDG", "Charles de Gaulle"),
				"2026-12-20T14:00:00",
				"2026-12-21T16:10:00",
				"P1DT2H10M",
				null,
				"999",
				null);
		DuffelOfferResponsePayload.Slice inboundSlice = new DuffelOfferResponsePayload.Slice(
				new DuffelOfferResponsePayload.Place("LIS", "Lisbon"),
				new DuffelOfferResponsePayload.Place("CDG", "Charles de Gaulle"),
				"P1DT2H10M",
				List.of(inboundSeg));

		DuffelOfferResponsePayload.Offer rawOffer = new DuffelOfferResponsePayload.Offer(
				"off_0001",
				"142.50",
				"EUR",
				"2026-11-26T16:00:00Z",
				new DuffelOfferResponsePayload.Carrier("ZZ", "Duffel Airways"),
				List.of(outboundSlice, inboundSlice));

		List<FlightOffer> offers = adapter.mapResponse(
				new DuffelOfferResponsePayload(new DuffelOfferResponsePayload.Data("orq_1", List.of(rawOffer))));

		assertThat(offers).hasSize(1);
		FlightOffer offer = offers.getFirst();
		assertThat(offer.id()).isEqualTo("off_0001");
		assertThat(offer.provider()).isEqualTo("duffel");
		assertThat(offer.totalAmount()).isEqualByComparingTo(new BigDecimal("142.50"));
		assertThat(offer.currency()).isEqualTo("EUR");
		assertThat(offer.airlineCode()).isEqualTo("ZZ");
		assertThat(offer.airlineName()).isEqualTo("Duffel Airways");
		assertThat(offer.expiresAt()).isEqualTo(Instant.parse("2026-11-26T16:00:00Z"));

		assertThat(offer.slices()).hasSize(2);
		assertThat(offer.slices().get(0).direction()).isEqualTo(SliceDirection.OUTBOUND);
		assertThat(offer.slices().get(0).durationMinutes()).isEqualTo(255);
		assertThat(offer.slices().get(0).stops()).isEqualTo(1);
		assertThat(offer.slices().get(0).departureAt()).isEqualTo(LocalDateTime.of(2026, 12, 15, 8, 15));
		assertThat(offer.slices().get(0).segments().get(0).flightNumber()).isEqualTo("ZZ104");
		assertThat(offer.slices().get(0).segments().get(0).operatingCarrierName()).isEqualTo("Duffel Airways");
		assertThat(offer.slices().get(0).segments().get(1).flightNumber()).isEqualTo("ZZ208");
		assertThat(offer.slices().get(0).segments().get(1).operatingCarrierName()).isEqualTo("Iberia Express");

		assertThat(offer.slices().get(1).direction()).isEqualTo(SliceDirection.INBOUND);
		assertThat(offer.slices().get(1).durationMinutes()).isEqualTo(26 * 60 + 10);
		assertThat(offer.slices().get(1).stops()).isEqualTo(0);
		assertThat(offer.slices().get(1).segments().get(0).marketingCarrierCode()).isEqualTo("ZZ");
		assertThat(offer.slices().get(1).segments().get(0).flightNumber()).isEqualTo("ZZ999");
	}

	@Test
	void returnsEmptyListWhenPayloadOrOffersAreMissing() {
		assertThat(adapter.mapResponse(null)).isEmpty();
		assertThat(adapter.mapResponse(new DuffelOfferResponsePayload(null))).isEmpty();
		assertThat(adapter.mapResponse(new DuffelOfferResponsePayload(new DuffelOfferResponsePayload.Data("orq_1", null))))
				.isEmpty();
	}

	@Test
	void throwsExternalProviderExceptionWhenTotalAmountIsInvalid() {
		DuffelOfferResponsePayload.Offer malformed = new DuffelOfferResponsePayload.Offer(
				"off_bad", "not-a-number", "EUR", null, null, List.of());

		assertThatThrownBy(() -> adapter.mapResponse(
				new DuffelOfferResponsePayload(new DuffelOfferResponsePayload.Data("orq_1", List.of(malformed)))))
				.isInstanceOf(ExternalProviderException.class)
				.hasMessageContaining("Invalid total_amount");
	}

	@Test
	void parsesIso8601DurationsSafely() {
		assertThat(DuffelFlightAdapter.parseDurationMinutes("PT2H35M")).isEqualTo(155);
		assertThat(DuffelFlightAdapter.parseDurationMinutes("P1DT2H10M")).isEqualTo(1570);
		assertThat(DuffelFlightAdapter.parseDurationMinutes("invalid")).isZero();
		assertThat(DuffelFlightAdapter.parseDurationMinutes(null)).isZero();
	}
}
