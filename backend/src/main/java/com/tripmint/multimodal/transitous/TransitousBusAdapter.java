package com.tripmint.multimodal.transitous;

import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.multimodal.BusTransportOption;
import com.tripmint.multimodal.PriceType;
import com.tripmint.multimodal.TransportMode;
import com.tripmint.multimodal.TransportOption;
import com.tripmint.multimodal.TransportProvider;
import com.tripmint.multimodal.TransportSegment;
import com.tripmint.multimodal.TripCompareRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Adapter for Transitous (MOTIS 2) free public transit API — COACH/BUS mode (no API key).
 * Activated when {@code tripmint.bus-provider.type=transitous}.
 * Returns real European bus/coach schedules with {@link PriceType#ESTIMATED} fares.
 */
@Component
@ConditionalOnProperty(name = "tripmint.bus-provider.type", havingValue = "transitous")
public class TransitousBusAdapter implements TransportProvider {

	private static final String PROVIDER_NAME = "transitous-bus";
	private static final DateTimeFormatter ISO_MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

	private final RestClient restClient;
	private final TransitousProperties properties;
	private final TransitousGeocoderService geocoder;

	@Autowired
	public TransitousBusAdapter(
			TransitousProperties properties,
			TransitousGeocoderService geocoder) {
		this(buildRestClient(properties), properties, geocoder);
	}

	public TransitousBusAdapter(RestClient restClient, TransitousProperties properties) {
		this(restClient, properties, null);
	}

	public TransitousBusAdapter(
			RestClient restClient,
			TransitousProperties properties,
			TransitousGeocoderService geocoder) {
		this.restClient = restClient;
		this.properties = properties;
		this.geocoder = geocoder;
	}

	@Override
	public TransportMode mode() {
		return TransportMode.BUS;
	}

	@Override
	public String providerName() {
		return PROVIDER_NAME;
	}

	@Override
	public List<TransportOption> search(TripCompareRequest request) {
		String from = TransitousTrainAdapter.CITY_COORDS.get(request.origin());
		if (from == null && geocoder != null) {
			from = geocoder.resolveCoords(request.origin()).orElse(null);
		}
		String to = TransitousTrainAdapter.CITY_COORDS.get(request.destination());
		if (to == null && geocoder != null) {
			to = geocoder.resolveCoords(request.destination()).orElse(null);
		}
		if (from == null || to == null) {
			return List.of();
		}
		String resolvedFrom = from;
		String resolvedTo = to;
		String departureIso = request.departureDate() + "T08:00:00Z";

		TransitousDtos.PlanResponse body;
		try {
			body = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/plan")
							.queryParam("fromPlace", resolvedFrom)
							.queryParam("toPlace", resolvedTo)
							.queryParam("time", departureIso)
							.queryParam("transitModes", "COACH,BUS")
							.build())
					.header(HttpHeaders.USER_AGENT, properties.userAgent())
					.retrieve()
					.body(TransitousDtos.PlanResponse.class);
		} catch (RestClientResponseException ex) {
			throw new ExternalProviderException(
					"Transitous Bus API returned HTTP " + ex.getStatusCode().value(), ex);
		} catch (ResourceAccessException ex) {
			throw new ProviderTimeoutException("Transitous Bus API timed out or is unreachable", ex);
		}

		if (body == null || body.itineraries() == null || body.itineraries().isEmpty()) {
			return List.of();
		}

		boolean roundTrip = request.returnDate() != null;
		int multiplier = roundTrip ? 2 : 1;
		AtomicInteger index = new AtomicInteger(1);

		return body.itineraries().stream()
				.limit(3)
				.map(itinerary -> mapItinerary(itinerary, request, multiplier, index.getAndIncrement()))
				.toList();
	}

	private TransportOption mapItinerary(
			TransitousDtos.Itinerary itinerary,
			TripCompareRequest request,
			int roundTripMultiplier,
			int index) {
		List<TransitousDtos.Leg> busLegs = itinerary.legs() == null
				? List.of()
				: itinerary.legs().stream()
						.filter(leg -> leg.mode() != null && !"WALK".equalsIgnoreCase(leg.mode()))
						.toList();
		List<TransitousDtos.Leg> sourceLegs = busLegs.isEmpty()
				? (itinerary.legs() == null ? List.of() : itinerary.legs())
				: busLegs;

		int oneWayMinutes = itinerary.duration() != null
				? Math.max(1, (int) (itinerary.duration() / 60))
				: 300;
		int stops = itinerary.transfers() != null
				? Math.max(0, itinerary.transfers())
				: Math.max(0, sourceLegs.size() - 1);

		String carrier = sourceLegs.stream()
				.map(leg -> leg.agencyName() != null && !leg.agencyName().isBlank()
						? leg.agencyName()
						: (leg.routeShortName() != null ? leg.routeShortName() : "Bus longue distance"))
				.findFirst()
				.orElse("Bus longue distance");

		BigDecimal baseOneWay = BigDecimal.valueOf(12.0 + oneWayMinutes * 0.08)
				.setScale(2, RoundingMode.HALF_UP);
		BigDecimal estimatedPrice = baseOneWay
				.multiply(BigDecimal.valueOf((long) request.passengers() * roundTripMultiplier))
				.setScale(2, RoundingMode.HALF_UP);

		List<TransportSegment> segments = sourceLegs.stream()
				.map(leg -> new TransportSegment(
						leg.from() != null && leg.from().name() != null ? leg.from().name() : request.origin(),
						leg.to() != null && leg.to().name() != null ? leg.to().name() : request.destination(),
						formatIso(leg.startTime()),
						formatIso(leg.endTime()),
						leg.duration() != null ? Math.max(1, (int) (leg.duration() / 60)) : oneWayMinutes,
						leg.agencyName() != null ? leg.agencyName() : carrier,
						leg.routeShortName() != null ? leg.routeShortName()
								: (leg.tripShortName() != null ? leg.tripShortName() : "BUS")))
				.toList();

		return new BusTransportOption(
				"transitous-bus-" + request.origin().toLowerCase() + "-" + request.destination().toLowerCase() + "-" + index,
				PROVIDER_NAME,
				carrier,
				estimatedPrice,
				"EUR",
				oneWayMinutes * roundTripMultiplier,
				stops,
				segments,
				PriceType.ESTIMATED);
	}

	private String formatIso(String raw) {
		if (raw == null || raw.isBlank()) {
			return "";
		}
		try {
			return OffsetDateTime.parse(raw).toLocalDateTime().format(ISO_MINUTE);
		} catch (RuntimeException ex) {
			return raw;
		}
	}

	private static RestClient buildRestClient(TransitousProperties properties) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(properties.connectTimeout());
		factory.setReadTimeout(properties.readTimeout());
		return RestClient.builder()
				.baseUrl(properties.baseUrl())
				.requestFactory(factory)
				.build();
	}
}
