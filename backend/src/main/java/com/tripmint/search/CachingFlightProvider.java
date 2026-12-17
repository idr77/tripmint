package com.tripmint.search;

import com.tripmint.common.CabinClass;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightSearchRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pattern Decorator wrapping any {@link FlightProvider} with a short-lived, bounded,
 * thread-safe in-memory LRU cache. Deliberately omits {@code maxBudget} from the cache key
 * so budget adjustments and fixed-date drill-downs reuse cached offers without extra HTTP calls.
 */
public class CachingFlightProvider implements FlightProvider {

	private final FlightProvider delegate;
	private final Clock clock;
	private final Duration ttl;
	private final int maxEntries;
	private final Object lock = new Object();
	private final Map<FlightCacheKey, CacheEntry> cache;

	public CachingFlightProvider(FlightProvider delegate, Clock clock, Duration ttl, int maxEntries) {
		if (delegate == null) {
			throw new IllegalArgumentException("delegate FlightProvider must not be null");
		}
		if (clock == null) {
			throw new IllegalArgumentException("clock must not be null");
		}
		if (ttl == null || ttl.isNegative() || ttl.isZero()) {
			throw new IllegalArgumentException("ttl must be strictly positive");
		}
		if (maxEntries <= 0) {
			throw new IllegalArgumentException("maxEntries must be strictly positive");
		}
		this.delegate = delegate;
		this.clock = clock;
		this.ttl = ttl;
		this.maxEntries = maxEntries;
		this.cache = new LinkedHashMap<>(16, 0.75f, true);
	}

	@Override
	public String providerName() {
		return delegate.providerName();
	}

	@Override
	public List<FlightOffer> searchFlights(FlightSearchRequest request) {
		return searchFlightsTracked(request).offers();
	}

	public CachedSearchResult searchFlightsTracked(FlightSearchRequest request) {
		FlightCacheKey key = FlightCacheKey.from(request);
		Instant now = clock.instant();

		synchronized (lock) {
			CacheEntry existing = cache.get(key);
			if (existing != null) {
				if (!existing.isExpired(now)) {
					return new CachedSearchResult(existing.offers(), true);
				}
				cache.remove(key);
			}
		}

		// Execute delegate OUTSIDE the lock so concurrent requests never wait on network I/O,
		// and provider exceptions are never cached.
		List<FlightOffer> fetched = List.copyOf(delegate.searchFlights(request));
		Instant expiresAt = clock.instant().plus(ttl);

		synchronized (lock) {
			cache.put(key, new CacheEntry(fetched, expiresAt));
			evictIfNeeded();
		}

		return new CachedSearchResult(fetched, false);
	}

	public void clear() {
		synchronized (lock) {
			cache.clear();
		}
	}

	public int size() {
		synchronized (lock) {
			return cache.size();
		}
	}

	private void evictIfNeeded() {
		Iterator<Map.Entry<FlightCacheKey, CacheEntry>> iterator = cache.entrySet().iterator();
		while (cache.size() > maxEntries && iterator.hasNext()) {
			iterator.next();
			iterator.remove();
		}
	}

	public record CachedSearchResult(List<FlightOffer> offers, boolean cacheHit) {
	}

	record FlightCacheKey(
			String origin,
			String destination,
			LocalDate departureDate,
			LocalDate returnDate,
			int passengers,
			CabinClass cabinClass,
			Integer maxStops) {

		static FlightCacheKey from(FlightSearchRequest request) {
			return new FlightCacheKey(
					request.origin(),
					request.destination(),
					request.departureDate(),
					request.returnDate(),
					request.passengers(),
					request.cabinClass(),
					request.maxStops());
		}
	}

	private record CacheEntry(List<FlightOffer> offers, Instant expiresAt) {

		boolean isExpired(Instant now) {
			return !now.isBefore(expiresAt);
		}
	}
}
