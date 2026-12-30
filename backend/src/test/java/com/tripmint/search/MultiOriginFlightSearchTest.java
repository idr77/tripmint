package com.tripmint.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tripmint.common.CabinClass;
import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.pricing.PriceSnapshotService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class MultiOriginFlightSearchTest {

	private static final Instant NOW = Instant.parse("2026-06-01T10:00:00Z");
	private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
	private static final LocalDate DEPARTURE = LocalDate.of(2026, 7, 10);
	private static final LocalDate RETURN = LocalDate.of(2026, 7, 17);

	@Test
	void flightSearchRequestNormalizesDeduplicatesExcludesEndpointsAndCapsAtThree() {
		FlightSearchRequest request = new FlightSearchRequest(
				" lys ",
				"cdg",
				DEPARTURE,
				RETURN,
				2,
				new BigDecimal("300.00"),
				CabinClass.ECONOMY,
				1,
				List.of("gva", "LYS", "cdg", " GVA ", "invalid", "mrs", "12", "bod", "nte"));

		assertEquals("LYS", request.origin());
		assertEquals("CDG", request.destination());
		assertEquals(List.of("GVA", "MRS", "BOD"), request.alternativeOrigins());

		FlightSearchRequest switched = request.withOrigin("gva");
		assertEquals("GVA", switched.origin());
		assertEquals(List.of(), switched.alternativeOrigins());

		FlightSearchRequest legacy = new FlightSearchRequest(
				"LYS", "CDG", DEPARTURE, RETURN, 1, null, CabinClass.ECONOMY, null);
		assertEquals(List.of(), legacy.alternativeOrigins());
	}

	@Test
	void flexibleFlightSearchRequestNormalizesDeduplicatesExcludesEndpointsAndCapsAtThree() {
		FlexibleFlightSearchRequest request = new FlexibleFlightSearchRequest(
				"lys",
				"cdg",
				DEPARTURE,
				DEPARTURE.plusDays(2),
				null,
				1,
				null,
				CabinClass.ECONOMY,
				null,
				List.of(" gva ", "lys", "cdg", "GVA", "mrs", "tls", "bod", "xx"));

		assertEquals(List.of("GVA", "MRS", "TLS"), request.alternativeOrigins());

		FlexibleFlightSearchRequest switched = request.withOrigin("mrs");
		assertEquals("MRS", switched.origin());
		assertEquals(List.of(), switched.alternativeOrigins());

		FlexibleFlightSearchRequest legacy = new FlexibleFlightSearchRequest(
				"LYS", "CDG", DEPARTURE, DEPARTURE.plusDays(2), null, 1, null, CabinClass.ECONOMY, null);
		assertEquals(List.of(), legacy.alternativeOrigins());
	}

	@Test
	void fixedSearchMergesDeduplicatesSortsCheapestFirstAndSetsOriginCodes() {
		FlightProvider provider = mock(FlightProvider.class);
		SearchLogService searchLogService = mock(SearchLogService.class);
		PriceSnapshotService priceSnapshotService = mock(PriceSnapshotService.class);
		when(provider.providerName()).thenReturn("stub");

		FlightOffer lysExpensive = offer("offer-lys-1", "LYS", "CDG", "220.00", 120);
		FlightOffer sharedOfferLys = offer("offer-shared", "LYS", "CDG", "180.00", 110);
		FlightOffer sharedOfferGva = offer("offer-shared", "GVA", "CDG", "150.00", 90);
		FlightOffer gvaCheapest = offer("offer-gva-1", "GVA", "CDG", "110.00", 95);

		when(provider.searchFlights(any(FlightSearchRequest.class))).thenAnswer(invocation -> {
			FlightSearchRequest req = invocation.getArgument(0);
			return switch (req.origin()) {
				case "LYS" -> List.of(lysExpensive, sharedOfferLys);
				case "GVA" -> List.of(sharedOfferGva, gvaCheapest);
				default -> List.of();
			};
		});

		FlightSearchService service = new FlightSearchService(
				provider, searchLogService, priceSnapshotService, CLOCK);

		FlightSearchRequest request = new FlightSearchRequest(
				"LYS", "CDG", DEPARTURE, RETURN, 1, null, CabinClass.ECONOMY, null, List.of("GVA"));

		FlightSearchResponse response = service.search(request);

		assertEquals(List.of("LYS", "GVA"), response.meta().originCodes());
		assertEquals(3, response.offers().size());
		assertEquals("offer-gva-1", response.offers().get(0).id());
		assertEquals("offer-shared", response.offers().get(1).id());
		assertEquals("LYS", response.offers().get(1).slices().getFirst().origin());
		assertEquals("offer-lys-1", response.offers().get(2).id());
		assertEquals(new BigDecimal("110.00"), response.meta().cheapestAvailablePrice());
	}

	@Test
	void fixedSearchToleratesSingleOriginFailureAndThrowsWhenAllFail() {
		FlightProvider provider = mock(FlightProvider.class);
		SearchLogService searchLogService = mock(SearchLogService.class);
		PriceSnapshotService priceSnapshotService = mock(PriceSnapshotService.class);
		when(provider.providerName()).thenReturn("stub");

		FlightOffer gvaOffer = offer("offer-gva-1", "GVA", "CDG", "130.00", 85);
		when(provider.searchFlights(any(FlightSearchRequest.class))).thenAnswer(invocation -> {
			FlightSearchRequest req = invocation.getArgument(0);
			if ("LYS".equals(req.origin())) {
				throw new ProviderTimeoutException("LYS timed out");
			}
			return List.of(gvaOffer);
		});

		FlightSearchService service = new FlightSearchService(
				provider, searchLogService, priceSnapshotService, CLOCK);
		FlightSearchRequest request = new FlightSearchRequest(
				"LYS", "CDG", DEPARTURE, null, 1, null, CabinClass.ECONOMY, null, List.of("GVA"));

		FlightSearchResponse partialSuccess = service.search(request);
		assertEquals(List.of("LYS", "GVA"), partialSuccess.meta().originCodes());
		assertEquals(1, partialSuccess.offers().size());
		assertEquals("offer-gva-1", partialSuccess.offers().getFirst().id());

		when(provider.searchFlights(any(FlightSearchRequest.class)))
				.thenThrow(new ExternalProviderException("Upstream down"));

		assertThrows(ExternalProviderException.class, () -> service.search(request));
	}

	@Test
	void flexibleSearchPicksCheaperOriginPerSlotAndExposesOriginCodes() {
		FlightProvider provider = mock(FlightProvider.class);
		SearchLogService searchLogService = mock(SearchLogService.class);
		PriceSnapshotService priceSnapshotService = mock(PriceSnapshotService.class);
		when(provider.providerName()).thenReturn("stub");

		when(provider.searchFlights(any(FlightSearchRequest.class))).thenAnswer(invocation -> {
			FlightSearchRequest req = invocation.getArgument(0);
			if ("LYS".equals(req.origin())) {
				return List.of(offer("lys-" + req.departureDate(), "LYS", "CDG", "200.00", 110));
			}
			if ("GVA".equals(req.origin())) {
				return List.of(offer("gva-" + req.departureDate(), "GVA", "CDG", "125.00", 90));
			}
			return List.of();
		});

		FlexibleFlightSearchService service = new FlexibleFlightSearchService(
				provider,
				new FlexibleDateWindowGenerator(),
				searchLogService,
				priceSnapshotService,
				new FlexibleSearchProperties(7, Duration.ofSeconds(25)),
				CLOCK);

		FlexibleFlightSearchRequest request = new FlexibleFlightSearchRequest(
				"LYS",
				"CDG",
				DEPARTURE,
				DEPARTURE.plusDays(1),
				null,
				1,
				null,
				CabinClass.ECONOMY,
				null,
				List.of("GVA"));

		FlexibleFlightSearchResponse response = service.searchFlexible(request);

		assertEquals(List.of("LYS", "GVA"), response.meta().originCodes());
		assertEquals(2, response.meta().evaluatedSlots());
		assertEquals(0, response.meta().failedSlots());
		assertEquals(2, response.slots().size());
		assertEquals("GVA", response.slots().getFirst().bestOffer().slices().getFirst().origin());
		assertEquals(new BigDecimal("125.00"), response.meta().cheapestAvailablePrice());
	}

	@Test
	void flexibleSearchCountsSlotAsEvaluatedOnPartialOriginFailureAndFailedWhenAllFail() {
		FlightProvider provider = mock(FlightProvider.class);
		SearchLogService searchLogService = mock(SearchLogService.class);
		PriceSnapshotService priceSnapshotService = mock(PriceSnapshotService.class);
		when(provider.providerName()).thenReturn("stub");

		LocalDate secondDay = DEPARTURE.plusDays(1);
		when(provider.searchFlights(any(FlightSearchRequest.class))).thenAnswer(invocation -> {
			FlightSearchRequest req = invocation.getArgument(0);
			if (req.departureDate().equals(secondDay)) {
				throw new ProviderTimeoutException("Slot timed out");
			}
			if ("LYS".equals(req.origin())) {
				throw new ExternalProviderException("LYS failed");
			}
			return List.of(offer("gva-only", "GVA", "CDG", "140.00", 95));
		});

		FlexibleFlightSearchService service = new FlexibleFlightSearchService(
				provider,
				new FlexibleDateWindowGenerator(),
				searchLogService,
				priceSnapshotService,
				new FlexibleSearchProperties(7, Duration.ofSeconds(25)),
				CLOCK);

		FlexibleFlightSearchRequest request = new FlexibleFlightSearchRequest(
				"LYS",
				"CDG",
				DEPARTURE,
				secondDay,
				null,
				1,
				null,
				CabinClass.ECONOMY,
				null,
				List.of("GVA"));

		FlexibleFlightSearchResponse response = service.searchFlexible(request);

		assertEquals(List.of("LYS", "GVA"), response.meta().originCodes());
		assertEquals(1, response.meta().evaluatedSlots());
		assertEquals(1, response.meta().failedSlots());
		assertEquals(1, response.slots().size());
		assertEquals("GVA", response.slots().getFirst().bestOffer().slices().getFirst().origin());
	}

	private static FlightOffer offer(String id, String origin, String destination, String price, int durationMinutes) {
		LocalDateTime dep = DEPARTURE.atTime(9, 0);
		LocalDateTime arr = dep.plusMinutes(durationMinutes);
		FlightSegment segment = new FlightSegment(origin, destination, dep, arr, durationMinutes, "AF", "Air France", "Air France", "AF100");
		FlightSlice slice = new FlightSlice(SliceDirection.OUTBOUND, origin, destination, dep, arr, durationMinutes, 0, List.of(segment));
		return new FlightOffer(id, "stub", new BigDecimal(price), "EUR", "AF", "Air France", NOW.plusSeconds(3600), List.of(slice));
	}
}
