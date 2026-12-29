package com.tripmint.search.serpapi;

import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.search.AirportProvider;
import com.tripmint.search.AirportSuggestion;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightProvider;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.FlightSegment;
import com.tripmint.search.FlightSlice;
import com.tripmint.search.SliceDirection;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Adapter for SerpAPI Google Flights live exact-date fares (free tier: 250 searches/month).
 * Activated when {@code tripmint.flight-provider.type=serpapi}.
 */
@Component("rawFlightProvider")
@ConditionalOnProperty(name = "tripmint.flight-provider.type", havingValue = "serpapi")
public class SerpApiFlightAdapter implements FlightProvider {

	private static final String PROVIDER_NAME = "serpapi-google-flights";
	private static final DateTimeFormatter SERP_DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	private final RestClient restClient;
	private final SerpApiProperties properties;
	private final AirportProvider airportProvider;

	@Autowired
	public SerpApiFlightAdapter(SerpApiProperties properties, AirportProvider airportProvider) {
		this(buildRestClient(properties), properties, airportProvider);
	}

	public SerpApiFlightAdapter(RestClient restClient, SerpApiProperties properties) {
		this(restClient, properties, null);
	}

	public SerpApiFlightAdapter(
			RestClient restClient,
			SerpApiProperties properties,
			AirportProvider airportProvider) {
		this.restClient = restClient;
		this.properties = properties;
		this.airportProvider = airportProvider;
	}

	@Override
	public String providerName() {
		return PROVIDER_NAME;
	}

	@Override
	public List<FlightOffer> searchFlights(FlightSearchRequest request) {
		if (properties.apiKey().isBlank()) {
			throw new ExternalProviderException("SerpAPI key is missing (SERPAPI_KEY)");
		}
		boolean oneWay = request.returnDate() == null;
		String departureIds = resolveAirportIds(request.origin());
		String arrivalIds = resolveAirportIds(request.destination());
		SerpApiDtos.GoogleFlightsResponse body;
		try {
			body = restClient.get()
					.uri(uriBuilder -> {
						var builder = uriBuilder
								.path("/search.json")
								.queryParam("engine", "google_flights")
								.queryParam("departure_id", departureIds)
								.queryParam("arrival_id", arrivalIds)
								.queryParam("outbound_date", request.departureDate().toString())
								.queryParam("currency", "EUR")
								.queryParam("hl", "fr")
								.queryParam("adults", request.passengers())
								.queryParam("type", oneWay ? "2" : "1")
								.queryParam("api_key", properties.apiKey());
						if (!oneWay) {
							builder.queryParam("return_date", request.returnDate().toString());
						}
						return builder.build();
					})
					.retrieve()
					.body(SerpApiDtos.GoogleFlightsResponse.class);
		} catch (RestClientResponseException ex) {
			throw new ExternalProviderException(
					"SerpAPI returned HTTP " + ex.getStatusCode().value(), ex);
		} catch (ResourceAccessException ex) {
			throw new ProviderTimeoutException("SerpAPI timed out or is unreachable", ex);
		}

		if (body == null) {
			return List.of();
		}
		List<SerpApiDtos.FlightGroup> groups = new ArrayList<>();
		if (body.bestFlights() != null) {
			groups.addAll(body.bestFlights());
		}
		if (body.otherFlights() != null) {
			groups.addAll(body.otherFlights());
		}
		if (groups.isEmpty()) {
			return List.of();
		}

		String googleFlightsUrl = body.searchMetadata() != null
				&& body.searchMetadata().googleFlightsUrl() != null
				&& !body.searchMetadata().googleFlightsUrl().isBlank()
				? body.searchMetadata().googleFlightsUrl()
				: null;

		AtomicInteger index = new AtomicInteger(1);
		return groups.stream()
				.filter(group -> group.price() != null && group.flights() != null && !group.flights().isEmpty())
				.limit(15)
				.map(group -> mapOffer(group, request, googleFlightsUrl, index.getAndIncrement()))
				.toList();
	}

	private FlightOffer mapOffer(
			SerpApiDtos.FlightGroup group,
			FlightSearchRequest request,
			String googleFlightsUrl,
			int index) {
		List<FlightSegment> segments = new ArrayList<>();
		for (SerpApiDtos.FlightLeg leg : group.flights()) {
			String origin = leg.departureAirport() != null && leg.departureAirport().id() != null
					? leg.departureAirport().id() : request.origin();
			String dest = leg.arrivalAirport() != null && leg.arrivalAirport().id() != null
					? leg.arrivalAirport().id() : request.destination();
			LocalDateTime dep = parseTime(
					leg.departureAirport() != null ? leg.departureAirport().time() : null,
					request.departureDate().atTime(9, 0));
			int dur = leg.duration() != null && leg.duration() > 0 ? leg.duration() : 120;
			LocalDateTime arr = parseTime(
					leg.arrivalAirport() != null ? leg.arrivalAirport().time() : null,
					dep.plusMinutes(dur));
			String airline = leg.airline() != null && !leg.airline().isBlank() ? leg.airline() : "Compagnie";
			String flightNo = leg.flightNumber() != null ? leg.flightNumber() : "";
			String code = flightNo.contains(" ") ? flightNo.split(" ")[0] : airline.substring(0, Math.min(2, airline.length())).toUpperCase();
			segments.add(new FlightSegment(origin, dest, dep, arr, dur, code, airline, airline, flightNo));
		}

		FlightSegment first = segments.getFirst();
		FlightSegment last = segments.getLast();
		int totalDuration = group.totalDuration() != null && group.totalDuration() > 0
				? group.totalDuration()
				: segments.stream().mapToInt(FlightSegment::durationMinutes).sum();
		int stops = Math.max(0, segments.size() - 1);

		FlightSlice outbound = new FlightSlice(
				SliceDirection.OUTBOUND,
				first.origin(),
				last.destination(),
				first.departureAt(),
				last.arrivalAt(),
				totalDuration,
				stops,
				List.copyOf(segments));

		List<FlightSlice> slices = new ArrayList<>();
		slices.add(outbound);
		// SerpAPI type=1 returns the round-trip total price; fetching return legs requires a second
		// API call (departure_token) that would double free-tier quota usage. We expose a lightweight
		// inbound summary slice so the UI accurately displays the return date and round-trip nature.
		if (request.returnDate() != null) {
			LocalDateTime backDep = request.returnDate().atTime(first.departureAt().toLocalTime());
			LocalDateTime backArr = backDep.plusMinutes(totalDuration);
			FlightSegment returnSeg = new FlightSegment(
					last.destination(),
					first.origin(),
					backDep,
					backArr,
					totalDuration,
					first.marketingCarrierCode(),
					first.marketingCarrierName() + " (horaire retour sur Google Flights)",
					first.operatingCarrierName(),
					first.flightNumber());
			slices.add(new FlightSlice(
					SliceDirection.INBOUND,
					last.destination(),
					first.origin(),
					backDep,
					backArr,
					totalDuration,
					stops,
					List.of(returnSeg)));
		}

		BigDecimal total = group.price().setScale(2, RoundingMode.HALF_UP);
		return new FlightOffer(
				"serp-" + request.origin().toLowerCase() + "-" + request.destination().toLowerCase() + "-" + index,
				PROVIDER_NAME,
				total,
				"EUR",
				first.marketingCarrierCode(),
				first.marketingCarrierName(),
				null,
				List.copyOf(slices),
				googleFlightsUrl);
	}

	private String resolveAirportIds(String code) {
		if (airportProvider == null || code == null || code.isBlank()) {
			return code;
		}
		String normalized = code.trim().toUpperCase();
		try {
			List<AirportSuggestion> matches = airportProvider.searchAirports(normalized);
			// Find city name matching this code (e.g. PAR -> "Paris", LON -> "London").
			String cityName = matches.stream()
					.filter(a -> normalized.equalsIgnoreCase(a.iataCode()))
					.map(AirportSuggestion::cityName)
					.filter(c -> c != null && !c.isBlank())
					.findFirst()
					.orElse(null);
			if (cityName == null) {
				return normalized;
			}
			// Expand city code dynamically using real airports sharing that cityName (never hardcoding!).
			List<String> airportCodes = airportProvider.searchAirports(cityName).stream()
					.filter(a -> cityName.equalsIgnoreCase(a.cityName()))
					.filter(a -> a.name() != null
							&& !a.name().toLowerCase().contains("tous")
							&& !a.name().toLowerCase().contains("all airports"))
					.map(a -> a.iataCode().toUpperCase())
					.filter(c -> !c.equals(normalized))
					.distinct()
					.limit(4)
					.collect(Collectors.toList());
			if (!airportCodes.isEmpty()) {
				return String.join(",", airportCodes);
			}
		} catch (RuntimeException ignored) {
			// Fall back to original code if autocomplete is unavailable.
		}
		return normalized;
	}

	private LocalDateTime parseTime(String raw, LocalDateTime fallback) {
		if (raw == null || raw.isBlank()) {
			return fallback;
		}
		try {
			return LocalDateTime.parse(raw.trim(), SERP_DT);
		} catch (RuntimeException ex) {
			return fallback;
		}
	}

	private static RestClient buildRestClient(SerpApiProperties properties) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(properties.connectTimeout());
		factory.setReadTimeout(properties.readTimeout());
		return RestClient.builder()
				.baseUrl(properties.baseUrl())
				.requestFactory(factory)
				.build();
	}
}
