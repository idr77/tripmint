package com.tripmint.search;

import com.tripmint.search.serpapi.SerpApiFlightAdapter;
import com.tripmint.search.serpapi.SerpApiProperties;
import com.tripmint.search.travelpayouts.TravelpayoutsFlightAdapter;
import com.tripmint.search.travelpayouts.TravelpayoutsProperties;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Composite flight provider combining multiple live providers with automatic fallback and
 * deduplication (US-F30 / US-T40).
 * Activated when {@code tripmint.flight-provider.type=composite}.
 * Queries SerpAPI Google Flights first (exact dates) and falls back to / merges with Travelpayouts.
 */
@Component("rawFlightProvider")
@ConditionalOnProperty(name = "tripmint.flight-provider.type", havingValue = "composite")
public class CompositeFlightProvider implements FlightProvider {

	private static final Logger log = LoggerFactory.getLogger(CompositeFlightProvider.class);

	private final List<FlightProvider> delegates;

	@Autowired
	public CompositeFlightProvider(
			SerpApiProperties serpApiProperties,
			TravelpayoutsProperties travelpayoutsProperties,
			AirportProvider airportProvider) {
		List<FlightProvider> list = new ArrayList<>();
		if (!serpApiProperties.apiKey().isBlank()) {
			list.add(new SerpApiFlightAdapter(serpApiProperties, airportProvider));
		}
		if (!travelpayoutsProperties.token().isBlank()) {
			list.add(new TravelpayoutsFlightAdapter(travelpayoutsProperties));
		}
		this.delegates = List.copyOf(list);
	}

	public CompositeFlightProvider(List<FlightProvider> delegates) {
		this.delegates = List.copyOf(delegates);
	}

	@Override
	public String providerName() {
		return "composite";
	}

	@Override
	public List<FlightOffer> searchFlights(FlightSearchRequest request) {
		Map<String, FlightOffer> deduped = new LinkedHashMap<>();
		RuntimeException lastFailure = null;

		for (FlightProvider delegate : delegates) {
			try {
				List<FlightOffer> offers = delegate.searchFlights(request);
				for (FlightOffer offer : offers) {
					String key = dedupKey(offer);
					deduped.putIfAbsent(key, offer);
				}
				// If a live exact-date provider (SerpAPI) returned results, stop to preserve fallback quotas.
				if (!deduped.isEmpty() && delegate.providerName().contains("serpapi")) {
					break;
				}
			} catch (RuntimeException ex) {
				lastFailure = ex;
				log.warn("Flight provider {} failed for {} -> {}: {}",
						delegate.providerName(), request.origin(), request.destination(), ex.getMessage());
			}
		}

		if (deduped.isEmpty() && lastFailure != null) {
			throw lastFailure;
		}
		return deduped.values().stream()
				.sorted(Comparator.comparing(FlightOffer::totalAmount))
				.toList();
	}

	private String dedupKey(FlightOffer offer) {
		String dep = offer.slices().isEmpty() ? "" : String.valueOf(offer.slices().getFirst().departureAt());
		return offer.airlineCode() + "|" + dep + "|" + offer.totalAmount();
	}
}
