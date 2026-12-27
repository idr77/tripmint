package com.tripmint.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmint.search.FlightProvider;
import com.tripmint.common.CabinClass;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.FlightSearchResponse;
import com.tripmint.search.FlightSegment;
import com.tripmint.search.FlightSlice;
import com.tripmint.search.SliceDirection;
import com.tripmint.pricing.PriceSnapshotService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FlightSearchServiceTest {

	private static final Instant FIXED_NOW = Instant.parse("2026-11-26T15:30:00Z");

	private FlightProvider flightProvider;
	private SearchLogService searchLogService;
	private PriceSnapshotService priceSnapshotService;
	private FlightSearchService service;

	@BeforeEach
	void setUp() {
		this.flightProvider = mock(FlightProvider.class);
		this.searchLogService = mock(SearchLogService.class);
		this.priceSnapshotService = mock(PriceSnapshotService.class);
		when(flightProvider.providerName()).thenReturn("duffel");
		this.service = new FlightSearchService(
				flightProvider,
				searchLogService,
				priceSnapshotService,
				Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
	}

	@Test
	void sortsByPriceAscendingThenDurationAndFiltersByBudgetInclusively() {
		FlightOffer slowCheap = offer("off_slow", "120.00", 210, 1);
		FlightOffer fastCheap = offer("off_fast", "120.00", 140, 0);
		FlightOffer exactBudget = offer("off_exact", "150.00", 130, 0);
		FlightOffer overBudget = offer("off_over", "150.01", 110, 0);
		when(flightProvider.searchFlights(any())).thenReturn(List.of(overBudget, slowCheap, exactBudget, fastCheap));

		FlightSearchRequest request = new FlightSearchRequest(
				"cdg", "lis",
				LocalDate.of(2026, 12, 15),
				LocalDate.of(2026, 12, 20),
				1,
				new BigDecimal("150.00"),
				CabinClass.ECONOMY,
				null);

		FlightSearchResponse response = service.search(request);

		assertThat(response.offers()).extracting(FlightOffer::id)
				.containsExactly("off_fast", "off_slow", "off_exact");
		assertThat(response.meta().totalReturned()).isEqualTo(3);
		assertThat(response.meta().filteredOutByBudget()).isEqualTo(1);
		assertThat(response.meta().cheapestAvailablePrice()).isEqualByComparingTo("120.00");
		assertThat(response.meta().provider()).isEqualTo("duffel");
		assertThat(response.meta().searchedAt()).isEqualTo(FIXED_NOW);
		verify(searchLogService).recordSearch(request, 3, new BigDecimal("120.00"), "duffel");
		verify(priceSnapshotService).recordSnapshot(
				"CDG",
				"LIS",
				LocalDate.of(2026, 12, 15),
				LocalDate.of(2026, 12, 20),
				CabinClass.ECONOMY,
				new BigDecimal("120.00"),
				"EUR",
				"duffel",
				com.tripmint.pricing.SnapshotSource.SEARCH);
	}

	@Test
	void returnsEmptyOffersWithCheapestAvailablePriceWhenAllOffersExceedBudget() {
		when(flightProvider.searchFlights(any())).thenReturn(List.of(
				offer("off_2", "340.00", 135, 0),
				offer("off_1", "310.00", 160, 1)));

		FlightSearchRequest request = new FlightSearchRequest(
				"CDG", "LIS",
				LocalDate.of(2026, 12, 15),
				null,
				1,
				new BigDecimal("200.00"),
				CabinClass.ECONOMY,
				null);

		FlightSearchResponse response = service.search(request);

		assertThat(response.offers()).isEmpty();
		assertThat(response.meta().totalReturned()).isZero();
		assertThat(response.meta().filteredOutByBudget()).isEqualTo(2);
		assertThat(response.meta().cheapestAvailablePrice()).isEqualByComparingTo("310.00");
		verify(searchLogService).recordSearch(request, 0, new BigDecimal("310.00"), "duffel");
	}

	@Test
	void filtersByMaxStopsBeforeComputingBudgetStats() {
		when(flightProvider.searchFlights(any())).thenReturn(List.of(
				offer("off_stop", "90.00", 240, 1),
				offer("off_direct", "140.00", 135, 0)));

		FlightSearchRequest request = new FlightSearchRequest(
				"CDG", "LIS",
				LocalDate.of(2026, 12, 15),
				null,
				1,
				new BigDecimal("150.00"),
				CabinClass.ECONOMY,
				0);

		FlightSearchResponse response = service.search(request);

		assertThat(response.offers()).extracting(FlightOffer::id).containsExactly("off_direct");
		assertThat(response.meta().cheapestAvailablePrice()).isEqualByComparingTo("140.00");
		assertThat(response.meta().filteredOutByBudget()).isZero();
	}

	@Test
	void handlesEmptyProviderResultGracefully() {
		when(flightProvider.searchFlights(any())).thenReturn(List.of());

		FlightSearchRequest request = new FlightSearchRequest(
				"PVD", "RAI",
				LocalDate.of(2026, 12, 15),
				null,
				1,
				new BigDecimal("250.00"),
				CabinClass.ECONOMY,
				null);

		FlightSearchResponse response = service.search(request);

		assertThat(response.offers()).isEmpty();
		assertThat(response.meta().totalReturned()).isZero();
		assertThat(response.meta().filteredOutByBudget()).isZero();
		assertThat(response.meta().cheapestAvailablePrice()).isNull();
		assertThat(response.meta().currency()).isEqualTo("EUR");
	}

	@Test
	void stillReturnsOffersWhenSearchLogPersistenceFails() {
		when(flightProvider.searchFlights(any())).thenReturn(List.of(offer("off_1", "99.00", 130, 0)));
		doThrow(new RuntimeException("DB connection temporarily unavailable"))
				.when(searchLogService)
				.recordSearch(any(), anyInt(), any(), anyString());

		FlightSearchRequest request = new FlightSearchRequest(
				"CDG", "LIS",
				LocalDate.of(2026, 12, 15),
				null,
				1,
				null,
				CabinClass.ECONOMY,
				null);

		FlightSearchResponse response = service.search(request);

		assertThat(response.offers()).hasSize(1);
		assertThat(response.offers().getFirst().id()).isEqualTo("off_1");
		verify(searchLogService).recordSearch(request, 1, new BigDecimal("99.00"), "duffel");
	}

	private FlightOffer offer(String id, String amount, int durationMinutes, int stops) {
		LocalDateTime dep = LocalDateTime.of(2026, 12, 15, 8, 0);
		LocalDateTime arr = dep.plusMinutes(durationMinutes);
		FlightSegment seg = new FlightSegment("CDG", "LIS", dep, arr, durationMinutes, "ZZ", "Duffel", "Duffel", "ZZ100");
		FlightSlice slice = new FlightSlice(
				SliceDirection.OUTBOUND, "CDG", "LIS", dep, arr, durationMinutes, stops, List.of(seg));
		return new FlightOffer(
				id, "duffel", new BigDecimal(amount), "EUR", "ZZ", "Duffel", FIXED_NOW.plusSeconds(1800), List.of(slice));
	}
}
