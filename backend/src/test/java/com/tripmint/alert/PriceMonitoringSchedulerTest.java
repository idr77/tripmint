package com.tripmint.alert;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmint.common.CabinClass;
import com.tripmint.search.FlexibleDateWindowGenerator;
import com.tripmint.search.FlexibleSearchProperties;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightProvider;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.FlightSegment;
import com.tripmint.search.FlightSlice;
import com.tripmint.search.SearchMode;
import com.tripmint.search.SliceDirection;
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
import org.springframework.test.util.ReflectionTestUtils;

class PriceMonitoringSchedulerTest {

	private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
	private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
	private static final LocalDate FUTURE = LocalDate.of(2026, 12, 20);

	private SavedSearchService savedSearchService;
	private AlertEvaluationService alertEvaluationService;
	private FlightProvider flightProvider;
	private PriceMonitoringScheduler scheduler;

	@BeforeEach
	void setUp() {
		savedSearchService = mock(SavedSearchService.class);
		alertEvaluationService = mock(AlertEvaluationService.class);
		flightProvider = mock(FlightProvider.class);
		scheduler = new PriceMonitoringScheduler(
				savedSearchService,
				alertEvaluationService,
				flightProvider,
				new FlexibleDateWindowGenerator(),
				new FlexibleSearchProperties(7, Duration.ofSeconds(25)),
				CLOCK);
	}

	@Test
	void deduplicatesIdenticalFixedSearchesWithinACycle() {
		when(flightProvider.providerName()).thenReturn("stub");
		when(flightProvider.searchFlights(any())).thenReturn(List.of(offer("89.50")));
		when(savedSearchService.findActiveBatch(50)).thenReturn(List.of(
				fixedSearch(1L, new BigDecimal("100.00")),
				fixedSearch(2L, new BigDecimal("90.00"))));

		scheduler.monitorPrices();

		verify(flightProvider, times(1)).searchFlights(any(FlightSearchRequest.class));
		verify(alertEvaluationService, times(1)).recordCheckAndNotify(eq(1L), any(EvaluationResult.class));
		verify(alertEvaluationService, times(1)).recordCheckAndNotify(eq(2L), any(EvaluationResult.class));
	}

	@Test
	void deactivatesExpiredFixedSearchWithoutCallingProvider() {
		SavedSearch expired = fixedSearch(1L, new BigDecimal("100.00"));
		ReflectionTestUtils.setField(expired, "departureDate", LocalDate.of(2026, 12, 16));
		when(savedSearchService.findActiveBatch(50)).thenReturn(List.of(expired));

		scheduler.monitorPrices();

		verify(savedSearchService).deactivate(1L);
		verify(flightProvider, never()).searchFlights(any());
		verify(alertEvaluationService, never()).recordCheckAndNotify(any(), any());
	}

	@Test
	void skipsSearchWhenProviderReturnsNoOffers() {
		when(flightProvider.searchFlights(any())).thenReturn(List.of());
		when(savedSearchService.findActiveBatch(50)).thenReturn(List.of(fixedSearch(1L, new BigDecimal("100.00"))));

		scheduler.monitorPrices();

		verify(alertEvaluationService, never()).recordCheckAndNotify(any(), any());
	}

	private SavedSearch fixedSearch(Long id, BigDecimal targetPrice) {
		SavedSearch saved = new SavedSearch(
				7L, "Trip", SearchMode.FIXED, "PAR", "LIS",
				FUTURE, null, null, null, null, 1, CabinClass.ECONOMY, 0, targetPrice, NOW);
		ReflectionTestUtils.setField(saved, "id", id);
		return saved;
	}

	private FlightOffer offer(String amount) {
		LocalDateTime dep = LocalDateTime.of(2026, 12, 20, 8, 0);
		LocalDateTime arr = dep.plusMinutes(120);
		FlightSegment segment = new FlightSegment(
				"CDG", "LIS", dep, arr, 120, "TP", "TAP Air Portugal", "TAP Air Portugal", "TP123");
		FlightSlice slice = new FlightSlice(
				SliceDirection.OUTBOUND, "CDG", "LIS", dep, arr, 120, 0, List.of(segment));
		return new FlightOffer(
				"off_1", "stub", new BigDecimal(amount), "EUR", "TP", "TAP Air Portugal",
				NOW.plusSeconds(1800), List.of(slice));
	}
}
