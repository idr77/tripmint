package com.tripmint.search.travelpayouts;

import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightProvider;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.FlightSegment;
import com.tripmint.search.FlightSlice;
import com.tripmint.search.SliceDirection;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Adapter for Travelpayouts Aviasales Data API v3 (real cached fares, free affiliate token).
 * Activated when {@code tripmint.flight-provider.type=travelpayouts}.
 */
@Component("rawFlightProvider")
@ConditionalOnProperty(name = "tripmint.flight-provider.type", havingValue = "travelpayouts")
public class TravelpayoutsFlightAdapter implements FlightProvider {

	private static final String PROVIDER_NAME = "travelpayouts";

	private final RestClient restClient;
	private final TravelpayoutsProperties properties;

	@Autowired
	public TravelpayoutsFlightAdapter(TravelpayoutsProperties properties) {
		this(buildRestClient(properties), properties);
	}

	public TravelpayoutsFlightAdapter(RestClient restClient, TravelpayoutsProperties properties) {
		this.restClient = restClient;
		this.properties = properties;
	}

	@Override
	public String providerName() {
		return PROVIDER_NAME;
	}

	@Override
	public List<FlightOffer> searchFlights(FlightSearchRequest request) {
		if (properties.token().isBlank()) {
			throw new ExternalProviderException(
					"Travelpayouts API token is missing (TRAVELPAYOUTS_TOKEN)");
		}
		boolean oneWay = request.returnDate() == null;
		String exactDeparture = request.departureDate().toString();
		String exactReturn = oneWay ? null : request.returnDate().toString();

		TravelpayoutsDtos.PricesResponse body = fetchPrices(
				request.origin(), request.destination(), exactDeparture, exactReturn, oneWay);

		// Travelpayouts is a cache of recent searches; when an exact date pair is absent,
		// fall back to the departure month (YYYY-MM) so users still see real airline fares.
		if (isEmpty(body)) {
			String monthDeparture = exactDeparture.substring(0, 7);
			String monthReturn = exactReturn != null ? exactReturn.substring(0, 7) : null;
			body = fetchPrices(request.origin(), request.destination(), monthDeparture, monthReturn, oneWay);
		}
		if (isEmpty(body) && !oneWay) {
			String monthDeparture = exactDeparture.substring(0, 7);
			body = fetchPrices(request.origin(), request.destination(), monthDeparture, null, true);
		}

		if (isEmpty(body)) {
			return List.of();
		}

		AtomicInteger index = new AtomicInteger(1);
		return body.data().stream()
				.filter(entry -> entry.price() != null)
				.map(entry -> mapOffer(entry, request, index.getAndIncrement()))
				.sorted(java.util.Comparator.comparingLong(offer -> {
					if (offer.slices().isEmpty()) {
						return Long.MAX_VALUE;
					}
					return Math.abs(java.time.temporal.ChronoUnit.DAYS.between(
							request.departureDate(), offer.slices().getFirst().departureAt().toLocalDate()));
				}))
				.toList();
	}

	private boolean isEmpty(TravelpayoutsDtos.PricesResponse body) {
		return body == null || body.data() == null || body.data().isEmpty();
	}

	private TravelpayoutsDtos.PricesResponse fetchPrices(
			String origin,
			String destination,
			String departureAt,
			String returnAt,
			boolean oneWay) {
		try {
			return restClient.get()
					.uri(uriBuilder -> {
						var builder = uriBuilder
								.path("/aviasales/v3/prices_for_dates")
								.queryParam("origin", origin)
								.queryParam("destination", destination)
								.queryParam("departure_at", departureAt)
								.queryParam("currency", "eur")
								.queryParam("one_way", oneWay)
								.queryParam("sorting", "price")
								.queryParam("limit", 20)
								.queryParam("token", properties.token());
						if (returnAt != null) {
							builder.queryParam("return_at", returnAt);
						}
						return builder.build();
					})
					.retrieve()
					.body(TravelpayoutsDtos.PricesResponse.class);
		} catch (RestClientResponseException ex) {
			throw new ExternalProviderException(
					"Travelpayouts API returned HTTP " + ex.getStatusCode().value(), ex);
		} catch (ResourceAccessException ex) {
			throw new ProviderTimeoutException(
					"Travelpayouts API timed out or is unreachable", ex);
		}
	}

	private FlightOffer mapOffer(
			TravelpayoutsDtos.FlightEntry entry,
			FlightSearchRequest request,
			int index) {
		String origin = firstNonBlank(entry.originAirport(), entry.origin(), request.origin());
		String destination = firstNonBlank(
				entry.destinationAirport(), entry.destination(), request.destination());
		String airline = firstNonBlank(entry.airline(), "XX");
		String flightNo = entry.flightNumber() != null && !entry.flightNumber().isBlank()
				? airline + entry.flightNumber()
				: airline;

		int outDuration = entry.durationTo() != null && entry.durationTo() > 0
				? entry.durationTo()
				: (entry.duration() != null && entry.duration() > 0 ? entry.duration() : 150);
		int outStops = entry.transfers() != null ? Math.max(0, entry.transfers()) : 0;
		LocalDateTime outDep = parseLocalDateTime(
				entry.departureAt(), request.departureDate().atTime(9, 0));
		LocalDateTime outArr = outDep.plusMinutes(outDuration);

		List<FlightSlice> slices = new ArrayList<>();
		slices.add(new FlightSlice(
				SliceDirection.OUTBOUND,
				origin,
				destination,
				outDep,
				outArr,
				outDuration,
				outStops,
				List.of(new FlightSegment(
						origin, destination, outDep, outArr, outDuration,
						airline, airline, airline, flightNo))));

		if (request.returnDate() != null) {
			int backDuration = entry.durationBack() != null && entry.durationBack() > 0
					? entry.durationBack()
					: outDuration;
			int backStops = entry.returnTransfers() != null
					? Math.max(0, entry.returnTransfers())
					: outStops;
			LocalDateTime backDep = parseLocalDateTime(
					entry.returnAt(), request.returnDate().atTime(15, 0));
			LocalDateTime backArr = backDep.plusMinutes(backDuration);
			slices.add(new FlightSlice(
					SliceDirection.INBOUND,
					destination,
					origin,
					backDep,
					backArr,
					backDuration,
					backStops,
					List.of(new FlightSegment(
							destination, origin, backDep, backArr, backDuration,
							airline, airline, airline, flightNo + "R"))));
		}

		BigDecimal total = entry.price()
				.multiply(BigDecimal.valueOf(request.passengers()))
				.setScale(2, RoundingMode.HALF_UP);
		Instant expiresAt = parseInstant(entry.expiresAt());
		String bookingUrl = entry.link() != null && !entry.link().isBlank()
				? (entry.link().startsWith("http") ? entry.link() : "https://www.aviasales.com" + entry.link())
				: null;

		return new FlightOffer(
				"tp-" + origin.toLowerCase() + "-" + destination.toLowerCase() + "-" + index,
				PROVIDER_NAME,
				total,
				"EUR",
				airline,
				airline,
				expiresAt,
				List.copyOf(slices),
				bookingUrl);
	}

	private LocalDateTime parseLocalDateTime(String raw, LocalDateTime fallback) {
		if (raw == null || raw.isBlank()) {
			return fallback;
		}
		try {
			return OffsetDateTime.parse(raw).toLocalDateTime();
		} catch (RuntimeException ex) {
			return fallback;
		}
	}

	private Instant parseInstant(String raw) {
		if (raw == null || raw.isBlank()) {
			return null;
		}
		try {
			return Instant.parse(raw);
		} catch (RuntimeException ex) {
			return null;
		}
	}

	private String firstNonBlank(String... values) {
		for (String value : values) {
			if (value != null && !value.isBlank()) {
				return value.trim().toUpperCase();
			}
		}
		return "";
	}

	private static RestClient buildRestClient(TravelpayoutsProperties properties) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(properties.connectTimeout());
		factory.setReadTimeout(properties.readTimeout());
		return RestClient.builder()
				.baseUrl(properties.baseUrl())
				.requestFactory(factory)
				.build();
	}
}
