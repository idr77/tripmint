package com.tripmint.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.common.CabinClass;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.FlightSegment;
import com.tripmint.search.FlightSlice;
import com.tripmint.search.SliceDirection;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CachingFlightProviderTest {

	private FlightProvider delegate;
	private MutableClock clock;
	private CachingFlightProvider cachingProvider;

	@BeforeEach
	void setUp() {
		this.delegate = mock(FlightProvider.class);
		when(delegate.providerName()).thenReturn("duffel");
		this.clock = new MutableClock(Instant.parse("2026-12-09T10:00:00Z"));
		this.cachingProvider = new CachingFlightProvider(delegate, clock, Duration.ofMinutes(10), 2);
	}

	@Test
	void cachesDelegateResultAndIgnoresMaxBudgetDifferences() {
		List<FlightOffer> expected = List.of(sampleOffer("off_1", "120.00"));
		when(delegate.searchFlights(any())).thenReturn(expected);

		FlightSearchRequest firstRequest = request("CDG", "LIS", LocalDate.of(2026, 12, 15), new BigDecimal("150.00"));
		FlightSearchRequest higherBudgetRequest =
				request("CDG", "LIS", LocalDate.of(2026, 12, 15), new BigDecimal("300.00"));

		CachingFlightProvider.CachedSearchResult first = cachingProvider.searchFlightsTracked(firstRequest);
		CachingFlightProvider.CachedSearchResult second = cachingProvider.searchFlightsTracked(higherBudgetRequest);

		assertThat(first.cacheHit()).isFalse();
		assertThat(first.offers()).isEqualTo(expected);
		assertThat(second.cacheHit()).isTrue();
		assertThat(second.offers()).isEqualTo(expected);
		assertThat(cachingProvider.providerName()).isEqualTo("duffel");
		verify(delegate, times(1)).searchFlights(any());
	}

	@Test
	void expiresCachedEntryAfterTtlElapses() {
		when(delegate.searchFlights(any()))
				.thenReturn(List.of(sampleOffer("off_1", "120.00")))
				.thenReturn(List.of(sampleOffer("off_2", "135.00")));

		FlightSearchRequest req = request("CDG", "LIS", LocalDate.of(2026, 12, 15), null);

		CachingFlightProvider.CachedSearchResult first = cachingProvider.searchFlightsTracked(req);
		clock.advance(Duration.ofMinutes(9).plusSeconds(59));
		CachingFlightProvider.CachedSearchResult stillFresh = cachingProvider.searchFlightsTracked(req);

		clock.advance(Duration.ofSeconds(1));
		CachingFlightProvider.CachedSearchResult refreshed = cachingProvider.searchFlightsTracked(req);

		assertThat(first.cacheHit()).isFalse();
		assertThat(stillFresh.cacheHit()).isTrue();
		assertThat(stillFresh.offers().getFirst().id()).isEqualTo("off_1");
		assertThat(refreshed.cacheHit()).isFalse();
		assertThat(refreshed.offers().getFirst().id()).isEqualTo("off_2");
		verify(delegate, times(2)).searchFlights(any());
	}

	@Test
	void evictsLeastRecentlyUsedEntryWhenCapacityExceeded() {
		when(delegate.searchFlights(any())).thenReturn(List.of(sampleOffer("off_1", "100.00")));

		FlightSearchRequest day1 = request("CDG", "LIS", LocalDate.of(2026, 12, 15), null);
		FlightSearchRequest day2 = request("CDG", "LIS", LocalDate.of(2026, 12, 16), null);
		FlightSearchRequest day3 = request("CDG", "LIS", LocalDate.of(2026, 12, 17), null);

		cachingProvider.searchFlightsTracked(day1);
		cachingProvider.searchFlightsTracked(day2);
		// Touch day1 so day2 becomes the least recently used entry
		assertThat(cachingProvider.searchFlightsTracked(day1).cacheHit()).isTrue();

		// Insert day3 -> evicts day2 (capacity = 2)
		cachingProvider.searchFlightsTracked(day3);

		assertThat(cachingProvider.size()).isEqualTo(2);
		assertThat(cachingProvider.searchFlightsTracked(day1).cacheHit()).isTrue();
		assertThat(cachingProvider.searchFlightsTracked(day2).cacheHit()).isFalse();
	}

	@Test
	void neverCachesProviderExceptions() {
		when(delegate.searchFlights(any()))
				.thenThrow(new ProviderTimeoutException("timeout"))
				.thenReturn(List.of(sampleOffer("off_recovered", "110.00")));

		FlightSearchRequest req = request("CDG", "LIS", LocalDate.of(2026, 12, 15), null);

		assertThatThrownBy(() -> cachingProvider.searchFlights(req))
				.isInstanceOf(ProviderTimeoutException.class);
		assertThat(cachingProvider.size()).isZero();

		CachingFlightProvider.CachedSearchResult recovered = cachingProvider.searchFlightsTracked(req);
		assertThat(recovered.cacheHit()).isFalse();
		assertThat(recovered.offers()).hasSize(1);
		verify(delegate, times(2)).searchFlights(any());
	}

	private static FlightSearchRequest request(
			String origin, String destination, LocalDate departureDate, BigDecimal maxBudget) {
		return new FlightSearchRequest(
				origin, destination, departureDate, null, 1, maxBudget, CabinClass.ECONOMY, null);
	}

	private static FlightOffer sampleOffer(String id, String amount) {
		LocalDateTime dep = LocalDateTime.of(2026, 12, 15, 8, 0);
		LocalDateTime arr = dep.plusMinutes(140);
		FlightSegment seg = new FlightSegment("CDG", "LIS", dep, arr, 140, "ZZ", "Duffel", "Duffel", "ZZ100");
		FlightSlice slice = new FlightSlice(
				SliceDirection.OUTBOUND, "CDG", "LIS", dep, arr, 140, 0, List.of(seg));
		return new FlightOffer(
				id,
				"duffel",
				new BigDecimal(amount),
				"EUR",
				"ZZ",
				"Duffel",
				Instant.parse("2026-12-09T10:30:00Z"),
				List.of(slice));
	}

	private static final class MutableClock extends Clock {

		private final AtomicReference<Instant> current;

		private MutableClock(Instant initial) {
			this.current = new AtomicReference<>(initial);
		}

		void advance(Duration duration) {
			current.updateAndGet(instant -> instant.plus(duration));
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return current.get();
		}
	}
}
