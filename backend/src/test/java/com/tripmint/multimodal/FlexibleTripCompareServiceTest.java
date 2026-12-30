package com.tripmint.multimodal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.search.FlexibleDateWindowGenerator;
import com.tripmint.search.FlexibleSearchProperties;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class FlexibleTripCompareServiceTest {

	private static final Instant FIXED_NOW = Instant.parse("2027-05-01T10:00:00Z");

	private final TripCompareService tripCompareService = mock(TripCompareService.class);
	private final FlexibleDateWindowGenerator windowGenerator = new FlexibleDateWindowGenerator();
	private final FlexibleSearchProperties properties = new FlexibleSearchProperties(7, Duration.ofSeconds(20));
	private final Clock clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);

	private final FlexibleTripCompareService service = new FlexibleTripCompareService(
			tripCompareService, windowGenerator, properties, clock);

	@Test
	void evaluatesThreeSlotsAcrossMixedModesAndSortsByPriceAndScore() {
		LocalDate d1 = LocalDate.of(2027, 5, 10);
		LocalDate d2 = LocalDate.of(2027, 5, 11);
		LocalDate d3 = LocalDate.of(2027, 5, 12);

		when(tripCompareService.compare(any(TripCompareRequest.class))).thenAnswer(inv -> {
			TripCompareRequest req = inv.getArgument(0);
			if (req.departureDate().equals(d1)) {
				return response(req, List.of(
						option("train-1", TransportMode.TRAIN, "Eurostar", "120.00", 140, 88.0),
						option("flight-1", TransportMode.FLIGHT, "Air France", "180.00", 80, 75.0)));
			}
			if (req.departureDate().equals(d2)) {
				return response(req, List.of(
						option("bus-2", TransportMode.BUS, "FlixBus", "65.00", 480, 72.0)));
			}
			return response(req, List.of(
					option("flight-3", TransportMode.FLIGHT, "Transavia", "95.00", 90, 94.5)));
		});

		FlexibleTripCompareRequest cheapestRequest = new FlexibleTripCompareRequest(
				"par", "lon", d1, d3, null, 1,
				List.of(TransportMode.FLIGHT, TransportMode.TRAIN, TransportMode.BUS),
				false, null, null, null, TripSortMode.CHEAPEST, List.of("gva", "par"));

		FlexibleTripCompareResponse cheapestResponse = service.compareFlexible(cheapestRequest);

		assertThat(cheapestResponse.meta().origin()).isEqualTo("PAR");
		assertThat(cheapestResponse.meta().destination()).isEqualTo("LON");
		assertThat(cheapestResponse.meta().evaluatedSlots()).isEqualTo(3);
		assertThat(cheapestResponse.meta().returnedSlots()).isEqualTo(3);
		assertThat(cheapestResponse.meta().filteredOutByBudget()).isZero();
		assertThat(cheapestResponse.meta().failedSlots()).isZero();
		assertThat(cheapestResponse.meta().currency()).isEqualTo("EUR");
		assertThat(cheapestResponse.meta().dataSource()).isEqualTo("STUB_DEMO");
		assertThat(cheapestResponse.meta().checkedAt()).isEqualTo(FIXED_NOW);
		assertThat(cheapestResponse.meta().originCodes()).containsExactly("PAR", "GVA");
		assertThat(cheapestResponse.slots()).extracting(s -> s.bestOption().mode())
				.containsExactly(TransportMode.BUS, TransportMode.FLIGHT, TransportMode.TRAIN);
		assertThat(cheapestResponse.slots().getFirst().budgetDelta()).isNull();
		assertThat(cheapestResponse.slots().getLast().matchingOptionsCount()).isEqualTo(2);

		ArgumentCaptor<TripCompareRequest> captor = ArgumentCaptor.forClass(TripCompareRequest.class);
		verify(tripCompareService, org.mockito.Mockito.times(3)).compare(captor.capture());
		assertThat(captor.getAllValues()).allMatch(r -> r.maxBudget() == null);

		FlexibleTripCompareRequest balancedRequest = new FlexibleTripCompareRequest(
				"PAR", "LON", d1, d3, null, 1,
				List.of(TransportMode.FLIGHT, TransportMode.TRAIN, TransportMode.BUS),
				false, null, null, null, TripSortMode.BALANCED, List.of());

		FlexibleTripCompareResponse balancedResponse = service.compareFlexible(balancedRequest);
		assertThat(balancedResponse.slots()).extracting(s -> s.bestOption().id())
				.containsExactly("flight-3", "train-1", "bus-2");
	}

	@Test
	void filtersSlotsOverMaxBudgetAndComputesNegativeBudgetDelta() {
		LocalDate d1 = LocalDate.of(2027, 5, 10);
		LocalDate d2 = LocalDate.of(2027, 5, 11);
		LocalDate d3 = LocalDate.of(2027, 5, 12);

		when(tripCompareService.compare(any(TripCompareRequest.class))).thenAnswer(inv -> {
			TripCompareRequest req = inv.getArgument(0);
			if (req.departureDate().equals(d1)) {
				return response(req, List.of(
						option("t1", TransportMode.TRAIN, "Eurostar", "85.50", 140, 91.0),
						option("f1", TransportMode.FLIGHT, "EasyJet", "100.00", 85, 80.0),
						option("f2", TransportMode.FLIGHT, "Air France", "145.00", 80, 70.0)));
			}
			if (req.departureDate().equals(d2)) {
				return response(req, List.of(
						option("f3", TransportMode.FLIGHT, "Air France", "130.00", 85, 85.0)));
			}
			return response(req, List.of(
					option("b3", TransportMode.BUS, "FlixBus", "100.00", 480, 78.0)));
		});

		FlexibleTripCompareRequest request = new FlexibleTripCompareRequest(
				"PAR", "LON", d1, d3, null, 1,
				null, false, null, null, new BigDecimal("100.00"), TripSortMode.CHEAPEST, null);

		FlexibleTripCompareResponse result = service.compareFlexible(request);

		assertThat(result.meta().evaluatedSlots()).isEqualTo(3);
		assertThat(result.meta().returnedSlots()).isEqualTo(2);
		assertThat(result.meta().filteredOutByBudget()).isEqualTo(1);
		assertThat(result.slots()).hasSize(2);
		assertThat(result.slots().getFirst().departureDate()).isEqualTo(d1);
		assertThat(result.slots().getFirst().budgetDelta()).isEqualByComparingTo("-14.50");
		assertThat(result.slots().getFirst().matchingOptionsCount()).isEqualTo(2);
		assertThat(result.slots().get(1).departureDate()).isEqualTo(d3);
		assertThat(result.slots().get(1).budgetDelta()).isEqualByComparingTo("0.00");
		assertThat(result.slots().get(1).matchingOptionsCount()).isEqualTo(1);
	}

	@Test
	void toleratesOneFailingSlotAndThrowsWhenAllSlotsFail() {
		LocalDate d1 = LocalDate.of(2027, 5, 10);
		LocalDate d2 = LocalDate.of(2027, 5, 11);

		when(tripCompareService.compare(any(TripCompareRequest.class))).thenAnswer(inv -> {
			TripCompareRequest req = inv.getArgument(0);
			if (req.departureDate().equals(d1)) {
				throw new ProviderTimeoutException("slot 1 timed out");
			}
			return response(req, List.of(
					option("t2", TransportMode.TRAIN, "Eurostar", "99.00", 140, 90.0)));
		});

		FlexibleTripCompareRequest request = new FlexibleTripCompareRequest(
				"PAR", "LON", d1, d2, null, 1,
				List.of(TransportMode.TRAIN), false, null, null, null, TripSortMode.BALANCED, List.of());

		FlexibleTripCompareResponse partial = service.compareFlexible(request);
		assertThat(partial.meta().evaluatedSlots()).isEqualTo(1);
		assertThat(partial.meta().failedSlots()).isEqualTo(1);
		assertThat(partial.slots()).hasSize(1);

		when(tripCompareService.compare(any(TripCompareRequest.class)))
				.thenThrow(new ExternalProviderException("all providers down"));

		assertThatThrownBy(() -> service.compareFlexible(request))
				.isInstanceOf(ExternalProviderException.class)
				.hasMessageContaining("all providers down");
	}

	@Test
	void rejectsSameOriginAndDestinationOrInvertedWindow() {
		LocalDate d1 = LocalDate.of(2027, 5, 10);
		LocalDate d2 = LocalDate.of(2027, 5, 12);

		FlexibleTripCompareRequest samePlace = new FlexibleTripCompareRequest(
				"PAR", "par", d1, d2, null, 1, null, false, null, null, null, null, null);
		assertThatThrownBy(() -> service.compareFlexible(samePlace))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("different");

		FlexibleTripCompareRequest inverted = new FlexibleTripCompareRequest(
				"PAR", "LON", d2, d1, null, 1, null, false, null, null, null, null, null);
		assertThatThrownBy(() -> service.compareFlexible(inverted))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("windowEndDate");
	}

	private static TripCompareResponse response(
			TripCompareRequest req, List<TripCompareOptionResponse> options) {
		TripCompareMeta meta = new TripCompareMeta(
				req.origin(),
				req.destination(),
				req.departureDate(),
				req.returnDate(),
				0,
				req.passengers(),
				req.maxBudget(),
				req.sortBy(),
				options.size(),
				0,
				List.of(),
				"STUB_DEMO",
				FIXED_NOW,
				req.alternativeOrigins().isEmpty()
						? List.of(req.origin())
						: List.of(req.origin(), req.alternativeOrigins().getFirst()));
		return new TripCompareResponse(meta, options);
	}

	private static TripCompareOptionResponse option(
			String id,
			TransportMode mode,
			String carrier,
			String price,
			int durationMinutes,
			double score) {
		BigDecimal amount = new BigDecimal(price);
		return new TripCompareOptionResponse(
				id, mode, "stub", carrier, amount, null, null, null,
				amount, "EUR", durationMinutes, 0, score, List.of(), List.of());
	}
}
