package com.tripmint.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmint.search.CachingFlightProvider;
import com.tripmint.search.FlightProvider;
import com.tripmint.search.FlexibleSearchProperties;
import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.common.CabinClass;
import com.tripmint.search.FlexibleDateSlotOffer;
import com.tripmint.search.FlexibleFlightSearchRequest;
import com.tripmint.search.FlexibleFlightSearchResponse;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.FlightSegment;
import com.tripmint.search.FlightSlice;
import com.tripmint.search.SliceDirection;
import com.tripmint.pricing.PriceSnapshotService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FlexibleFlightSearchServiceTest {

	private static final Instant FIXED_NOW = Instant.parse("2026-12-09T14:00:00Z");

	private FlightProvider flightProvider;
	private SearchLogService searchLogService;
	private PriceSnapshotService priceSnapshotService;
	private FlexibleFlightSearchService service;

	@BeforeEach
	void setUp() {
		this.flightProvider = mock(FlightProvider.class);
		this.searchLogService = mock(SearchLogService.class);
		this.priceSnapshotService = mock(PriceSnapshotService.class);
		when(flightProvider.providerName()).thenReturn("duffel");
		this.service = new FlexibleFlightSearchService(
				flightProvider,
				new FlexibleDateWindowGenerator(),
				searchLogService,
				priceSnapshotService,
				new FlexibleSearchProperties(7, Duration.ofSeconds(25)),
				Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
	}

	@Test
	void selectsBestOfferPerSlotFiltersStrictlyByBudgetAndRanksByPriceDurationDate() {
		LocalDate d1 = LocalDate.of(2026, 12, 10);
		LocalDate d2 = LocalDate.of(2026, 12, 11);
		LocalDate d3 = LocalDate.of(2026, 12, 12);

		when(flightProvider.searchFlights(any())).thenAnswer(invocation -> {
			FlightSearchRequest slotReq = invocation.getArgument(0);
			if (d1.equals(slotReq.departureDate())) {
				return List.of(
						offer("d1_slow", "180.00", 200, 1, d1),
						offer("d1_fast", "180.00", 130, 0, d1),
						offer("d1_over", "250.00", 120, 0, d1));
			}
			if (d2.equals(slotReq.departureDate())) {
				return List.of(
						offer("d2_cheap", "156.63", 145, 0, d2),
						offer("d2_second", "210.00", 140, 0, d2));
			}
			// d3 exceeds budget 220.00
			return List.of(offer("d3_over", "235.00", 135, 0, d3));
		});

		FlexibleFlightSearchRequest request = new FlexibleFlightSearchRequest(
				"PAR", "LIS", d1, LocalDate.of(2026, 12, 17), 5, 1, new BigDecimal("220.00"), CabinClass.ECONOMY, null);

		FlexibleFlightSearchResponse response = service.searchFlexible(request);

		assertThat(response.slots()).hasSize(2);
		assertThat(response.slots()).extracting(FlexibleDateSlotOffer::departureDate).containsExactly(d2, d1);
		assertThat(response.slots().getFirst().bestOffer().id()).isEqualTo("d2_cheap");
		assertThat(response.slots().getFirst().budgetDelta()).isEqualByComparingTo("-63.37");
		assertThat(response.slots().getFirst().matchingOffersCount()).isEqualTo(2);

		assertThat(response.slots().get(1).bestOffer().id()).isEqualTo("d1_fast");
		assertThat(response.slots().get(1).budgetDelta()).isEqualByComparingTo("-40.00");
		assertThat(response.slots().get(1).matchingOffersCount()).isEqualTo(2);

		assertThat(response.meta().evaluatedSlots()).isEqualTo(3);
		assertThat(response.meta().returnedSlots()).isEqualTo(2);
		assertThat(response.meta().filteredOutByBudget()).isEqualTo(1);
		assertThat(response.meta().failedSlots()).isZero();
		assertThat(response.meta().cheapestAvailablePrice()).isEqualByComparingTo("156.63");
		assertThat(response.meta().cheapestAvailableDepartureDate()).isEqualTo(d2);
		assertThat(response.meta().searchedAt()).isEqualTo(FIXED_NOW);

		verify(searchLogService).recordFlexibleSearch(request, 2, new BigDecimal("156.63"), "duffel");
	}

	@Test
	void returnsEmptySlotsWithCheapestFeedbackWhenAllSlotsExceedBudget() {
		LocalDate d1 = LocalDate.of(2026, 12, 10);
		LocalDate d2 = LocalDate.of(2026, 12, 11);

		when(flightProvider.searchFlights(any())).thenAnswer(invocation -> {
			FlightSearchRequest slotReq = invocation.getArgument(0);
			if (d1.equals(slotReq.departureDate())) {
				return List.of(offer("d1_off", "260.00", 140, 0, d1));
			}
			return List.of(offer("d2_off", "230.00", 140, 0, d2));
		});

		FlexibleFlightSearchRequest request = new FlexibleFlightSearchRequest(
				"CDG", "LIS", d1, d2, null, 1, new BigDecimal("200.00"), CabinClass.ECONOMY, null);

		FlexibleFlightSearchResponse response = service.searchFlexible(request);

		assertThat(response.slots()).isEmpty();
		assertThat(response.meta().evaluatedSlots()).isEqualTo(2);
		assertThat(response.meta().returnedSlots()).isZero();
		assertThat(response.meta().filteredOutByBudget()).isEqualTo(2);
		assertThat(response.meta().cheapestAvailablePrice()).isEqualByComparingTo("230.00");
		assertThat(response.meta().cheapestAvailableDepartureDate()).isEqualTo(d2);
		verify(searchLogService).recordFlexibleSearch(request, 0, new BigDecimal("230.00"), "duffel");
	}

	@Test
	void returnsAvailableSlotsAndFailedCountOnPartialProviderFailure() {
		LocalDate d1 = LocalDate.of(2026, 12, 10);
		LocalDate d2 = LocalDate.of(2026, 12, 11);
		LocalDate d3 = LocalDate.of(2026, 12, 12);

		when(flightProvider.searchFlights(any())).thenAnswer(invocation -> {
			FlightSearchRequest slotReq = invocation.getArgument(0);
			if (d2.equals(slotReq.departureDate())) {
				throw new ProviderTimeoutException("Slot timed out");
			}
			return List.of(offer("off_" + slotReq.departureDate(), "150.00", 130, 0, slotReq.departureDate()));
		});

		FlexibleFlightSearchRequest request = new FlexibleFlightSearchRequest(
				"CDG", "LIS", d1, d3, null, 1, null, CabinClass.ECONOMY, null);

		FlexibleFlightSearchResponse response = service.searchFlexible(request);

		assertThat(response.slots()).hasSize(2);
		assertThat(response.meta().evaluatedSlots()).isEqualTo(2);
		assertThat(response.meta().failedSlots()).isEqualTo(1);
		assertThat(response.slots().getFirst().budgetDelta()).isNull();
	}

	@Test
	void throwsProviderTimeoutWhenAllSlotsTimeOut() {
		when(flightProvider.searchFlights(any())).thenThrow(new ProviderTimeoutException("timeout"));

		FlexibleFlightSearchRequest request = new FlexibleFlightSearchRequest(
				"STN", "LHR", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 11), null, 1, null,
				CabinClass.ECONOMY, null);

		assertThatThrownBy(() -> service.searchFlexible(request))
				.isInstanceOf(ProviderTimeoutException.class);
	}

	@Test
	void throwsExternalProviderExceptionWhenAllSlotsFailWithProviderError() {
		when(flightProvider.searchFlights(any())).thenThrow(new ExternalProviderException("500 upstream"));

		FlexibleFlightSearchRequest request = new FlexibleFlightSearchRequest(
				"CDG", "LIS", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 11), null, 1, null,
				CabinClass.ECONOMY, null);

		assertThatThrownBy(() -> service.searchFlexible(request))
				.isInstanceOf(ExternalProviderException.class);
	}

	@Test
	void tracksCacheHitsWhenWrappedInCachingFlightProvider() {
		Clock fixedClock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
		CachingFlightProvider cachingProvider =
				new CachingFlightProvider(flightProvider, fixedClock, Duration.ofMinutes(10), 50);
		FlexibleFlightSearchService cachedService = new FlexibleFlightSearchService(
				cachingProvider,
				new FlexibleDateWindowGenerator(),
				searchLogService,
				priceSnapshotService,
				new FlexibleSearchProperties(7, Duration.ofSeconds(25)),
				fixedClock);

		LocalDate d1 = LocalDate.of(2026, 12, 10);
		LocalDate d2 = LocalDate.of(2026, 12, 11);
		when(flightProvider.searchFlights(any())).thenReturn(List.of(offer("off_1", "140.00", 130, 0, d1)));

		FlexibleFlightSearchRequest first = new FlexibleFlightSearchRequest(
				"CDG", "LIS", d1, d2, null, 1, new BigDecimal("150.00"), CabinClass.ECONOMY, null);
		FlexibleFlightSearchRequest secondWithDifferentBudget = new FlexibleFlightSearchRequest(
				"CDG", "LIS", d1, d2, null, 1, new BigDecimal("200.00"), CabinClass.ECONOMY, null);

		FlexibleFlightSearchResponse r1 = cachedService.searchFlexible(first);
		FlexibleFlightSearchResponse r2 = cachedService.searchFlexible(secondWithDifferentBudget);

		assertThat(r1.meta().cacheHits()).isZero();
		assertThat(r2.meta().cacheHits()).isEqualTo(2);
	}

	@Test
	void stillReturnsResultsWhenSearchLogPersistenceFails() {
		LocalDate d1 = LocalDate.of(2026, 12, 10);
		when(flightProvider.searchFlights(any())).thenReturn(List.of(offer("off_1", "125.00", 130, 0, d1)));
		doThrow(new RuntimeException("DB unavailable"))
				.when(searchLogService)
				.recordFlexibleSearch(any(), anyInt(), any(), anyString());

		FlexibleFlightSearchRequest request = new FlexibleFlightSearchRequest(
				"CDG", "LIS", d1, d1, null, 1, null, CabinClass.ECONOMY, null);

		FlexibleFlightSearchResponse response = service.searchFlexible(request);

		assertThat(response.slots()).hasSize(1);
		verify(searchLogService).recordFlexibleSearch(request, 1, new BigDecimal("125.00"), "duffel");
	}

	private static FlightOffer offer(String id, String amount, int durationMinutes, int stops, LocalDate date) {
		LocalDateTime dep = date.atTime(8, 0);
		LocalDateTime arr = dep.plusMinutes(durationMinutes);
		FlightSegment seg = new FlightSegment("ORY", "LIS", dep, arr, durationMinutes, "ZZ", "Duffel", "Duffel", "ZZ100");
		FlightSlice slice = new FlightSlice(
				SliceDirection.OUTBOUND, "ORY", "LIS", dep, arr, durationMinutes, stops, List.of(seg));
		return new FlightOffer(
				id, "duffel", new BigDecimal(amount), "EUR", "ZZ", "Duffel", FIXED_NOW.plusSeconds(1800), List.of(slice));
	}
}
