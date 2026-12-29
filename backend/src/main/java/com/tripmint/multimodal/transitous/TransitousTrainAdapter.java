package com.tripmint.multimodal.transitous;

import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.multimodal.PriceType;
import com.tripmint.multimodal.TrainTransportOption;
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
import java.util.Map;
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
 * Adapter for Transitous (MOTIS 2) free public transit API (no API key required).
 * Activated when {@code tripmint.train-provider.type=transitous}.
 * Returns real European train schedules/stations with {@link PriceType#ESTIMATED} fares.
 */
@Component
@ConditionalOnProperty(name = "tripmint.train-provider.type", havingValue = "transitous")
public class TransitousTrainAdapter implements TransportProvider {

	private static final String PROVIDER_NAME = "transitous";
	private static final DateTimeFormatter ISO_MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

	static final Map<String, String> CITY_COORDS = Map.ofEntries(
			Map.entry("PAR", "48.8443,2.3744"),
			Map.entry("CDG", "49.0047,2.5711"),
			Map.entry("ORY", "48.7262,2.3652"),
			Map.entry("LON", "51.5319,-0.1263"),
			Map.entry("LHR", "51.4700,-0.4543"),
			Map.entry("LGW", "51.1537,-0.1821"),
			Map.entry("BRU", "50.8357,4.3365"),
			Map.entry("AMS", "52.3791,4.9003"),
			Map.entry("LYS", "45.7606,4.8594"),
			Map.entry("MRS", "43.3026,5.3804"),
			Map.entry("BOD", "44.8258,-0.5561"),
			Map.entry("NCE", "43.7044,7.2619"),
			Map.entry("TLS", "43.6112,1.4536"),
			Map.entry("LIL", "50.6388,3.0757"),
			Map.entry("NTE", "47.2173,-1.5419"),
			Map.entry("RNS", "48.1035,-1.6725"),
			Map.entry("SXB", "48.5851,7.7344"),
			Map.entry("MPL", "43.6047,3.8806"),
			Map.entry("LDE", "43.2398,0.0695"),
			Map.entry("BIQ", "43.4594,-1.5458"),
			Map.entry("GVA", "46.2102,6.1424"),
			Map.entry("ZRH", "47.3782,8.5402"),
			Map.entry("FRA", "50.1072,8.6638"),
			Map.entry("MUC", "48.1402,11.5583"),
			Map.entry("BER", "52.5251,13.3694"),
			Map.entry("BCN", "41.3791,2.1401"),
			Map.entry("MAD", "40.4065,-3.6896"),
			Map.entry("MIL", "45.4859,9.2043"),
			Map.entry("ROM", "41.9009,12.5020"));

	private final RestClient restClient;
	private final TransitousProperties properties;
	private final TransitousGeocoderService geocoder;

	@Autowired
	public TransitousTrainAdapter(
			TransitousProperties properties,
			TransitousGeocoderService geocoder) {
		this(buildRestClient(properties), properties, geocoder);
	}

	public TransitousTrainAdapter(RestClient restClient, TransitousProperties properties) {
		this(restClient, properties, null);
	}

	public TransitousTrainAdapter(
			RestClient restClient,
			TransitousProperties properties,
			TransitousGeocoderService geocoder) {
		this.restClient = restClient;
		this.properties = properties;
		this.geocoder = geocoder;
	}

	@Override
	public TransportMode mode() {
		return TransportMode.TRAIN;
	}

	@Override
	public String providerName() {
		return PROVIDER_NAME;
	}

	@Override
	public List<TransportOption> search(TripCompareRequest request) {
		String from = CITY_COORDS.get(request.origin());
		if (from == null && geocoder != null) {
			from = geocoder.resolveCoords(request.origin()).orElse(null);
		}
		String to = CITY_COORDS.get(request.destination());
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
							.queryParam("transitModes", "RAIL,HIGHSPEED_RAIL,REGIONAL_RAIL,LONG_DISTANCE")
							.build())
					.header(HttpHeaders.USER_AGENT, properties.userAgent())
					.retrieve()
					.body(TransitousDtos.PlanResponse.class);
		} catch (RestClientResponseException ex) {
			throw new ExternalProviderException(
					"Transitous API returned HTTP " + ex.getStatusCode().value(), ex);
		} catch (ResourceAccessException ex) {
			throw new ProviderTimeoutException("Transitous API timed out or is unreachable", ex);
		}

		if (body == null || body.itineraries() == null || body.itineraries().isEmpty()) {
			return List.of();
		}

		boolean roundTrip = request.returnDate() != null;
		int multiplier = roundTrip ? 2 : 1;
		AtomicInteger index = new AtomicInteger(1);

		return body.itineraries().stream()
				.limit(4)
				.map(itinerary -> mapItinerary(itinerary, request, multiplier, index.getAndIncrement()))
				.toList();
	}

	private TransportOption mapItinerary(
			TransitousDtos.Itinerary itinerary,
			TripCompareRequest request,
			int roundTripMultiplier,
			int index) {
		List<TransitousDtos.Leg> railLegs = itinerary.legs() == null
				? List.of()
				: itinerary.legs().stream()
						.filter(leg -> leg.mode() != null && !"WALK".equalsIgnoreCase(leg.mode()))
						.toList();
		List<TransitousDtos.Leg> sourceLegs = railLegs.isEmpty()
				? (itinerary.legs() == null ? List.of() : itinerary.legs())
				: railLegs;

		int oneWayMinutes = itinerary.duration() != null
				? Math.max(1, (int) (itinerary.duration() / 60))
				: 180;
		int stops = itinerary.transfers() != null
				? Math.max(0, itinerary.transfers())
				: Math.max(0, sourceLegs.size() - 1);

		String carrier = sourceLegs.stream()
				.map(leg -> leg.agencyName() != null && !leg.agencyName().isBlank()
						? leg.agencyName()
						: (leg.routeShortName() != null ? leg.routeShortName() : "Train européen"))
				.findFirst()
				.orElse("Train européen");

		BigDecimal baseOneWay = BigDecimal.valueOf(29.0 + oneWayMinutes * 0.24)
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
								: (leg.tripShortName() != null ? leg.tripShortName() : "RAIL")))
				.toList();

		return new TrainTransportOption(
				"transitous-" + request.origin().toLowerCase() + "-" + request.destination().toLowerCase() + "-" + index,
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
