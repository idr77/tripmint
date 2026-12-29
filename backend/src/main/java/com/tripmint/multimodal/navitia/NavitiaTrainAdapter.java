package com.tripmint.multimodal.navitia;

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
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Base64;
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
 * Adapter for SNCF / Navitia Open Data journeys API (US-F24 / US-T31).
 * Activated when {@code tripmint.train-provider.type=navitia}.
 * Returns real schedules/stations with {@link PriceType#ESTIMATED} fares (public Open Data omits commercial prices).
 */
@Component
@ConditionalOnProperty(name = "tripmint.train-provider.type", havingValue = "navitia")
public class NavitiaTrainAdapter implements TransportProvider {

	private static final String PROVIDER_NAME = "navitia-sncf";
	private static final DateTimeFormatter NAVITIA_DT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
	private static final DateTimeFormatter ISO_MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

	private static final Map<String, String> CITY_STOP_AREAS = Map.ofEntries(
			Map.entry("PAR", "stop_area:SNCF:87686006"),
			Map.entry("CDG", "stop_area:SNCF:87271494"),
			Map.entry("ORY", "stop_area:SNCF:87686006"),
			Map.entry("LYS", "stop_area:SNCF:87723197"),
			Map.entry("MRS", "stop_area:SNCF:87751008"),
			Map.entry("BOD", "stop_area:SNCF:87581009"),
			Map.entry("NCE", "stop_area:SNCF:87756056"),
			Map.entry("TLS", "stop_area:SNCF:87611004"),
			Map.entry("LIL", "stop_area:SNCF:87286005"),
			Map.entry("BRU", "stop_area:SNCF:88140013"),
			Map.entry("LON", "stop_area:SNCF:70154007"),
			Map.entry("AMS", "stop_area:SNCF:84000580"));

	private final RestClient restClient;
	private final NavitiaProperties properties;

	@Autowired
	public NavitiaTrainAdapter(NavitiaProperties properties) {
		this(buildRestClient(properties), properties);
	}

	public NavitiaTrainAdapter(RestClient restClient, NavitiaProperties properties) {
		this.restClient = restClient;
		this.properties = properties;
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
		if (properties.apiKey().isBlank()) {
			throw new ExternalProviderException("Navitia API key is missing (NAVITIA_API_KEY)");
		}
		String from = CITY_STOP_AREAS.getOrDefault(request.origin(), request.origin());
		String to = CITY_STOP_AREAS.getOrDefault(request.destination(), request.destination());
		String departureIso = request.departureDate().format(DateTimeFormatter.BASIC_ISO_DATE) + "T080000";
		String basicToken = Base64.getEncoder()
				.encodeToString((properties.apiKey() + ":").getBytes(StandardCharsets.UTF_8));

		NavitiaDtos.JourneysResponse body;
		try {
			body = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/coverage/sncf/journeys")
							.queryParam("from", from)
							.queryParam("to", to)
							.queryParam("datetime", departureIso)
							.queryParam("count", 5)
							.build())
					.header(HttpHeaders.AUTHORIZATION, "Basic " + basicToken)
					.retrieve()
					.body(NavitiaDtos.JourneysResponse.class);
		} catch (RestClientResponseException ex) {
			throw new ExternalProviderException(
					"Navitia API returned HTTP " + ex.getStatusCode().value(), ex);
		} catch (ResourceAccessException ex) {
			throw new ProviderTimeoutException("Navitia API timed out or is unreachable", ex);
		}

		if (body == null || body.journeys() == null || body.journeys().isEmpty()) {
			return List.of();
		}

		boolean roundTrip = request.returnDate() != null;
		int multiplier = roundTrip ? 2 : 1;
		AtomicInteger index = new AtomicInteger(1);

		return body.journeys().stream()
				.limit(5)
				.map(journey -> mapJourney(journey, request, multiplier, index.getAndIncrement()))
				.map(TransportOption.class::cast)
				.toList();
	}

	private TrainTransportOption mapJourney(
			NavitiaDtos.Journey journey,
			TripCompareRequest request,
			int multiplier,
			int index) {
		int oneWayMinutes = Math.max(15, Math.round(journey.duration() / 60.0f));
		List<TransportSegment> segments = journey.sections() == null
				? List.of()
				: journey.sections().stream()
						.filter(section -> "public_transport".equalsIgnoreCase(section.type()))
						.map(this::mapSegment)
						.toList();

		String carrier = segments.isEmpty()
				? "SNCF / Train"
				: segments.getFirst().carrierName();
		BigDecimal estimatedPrice = estimateFare(oneWayMinutes, request.passengers(), multiplier);
		String id = "navitia-" + request.origin().toLowerCase() + "-" + request.destination().toLowerCase() + "-" + index;

		return new TrainTransportOption(
				id,
				PROVIDER_NAME,
				carrier,
				estimatedPrice,
				"EUR",
				oneWayMinutes * multiplier,
				Math.max(0, journey.nbTransfers()),
				segments,
				PriceType.ESTIMATED);
	}

	private TransportSegment mapSegment(NavitiaDtos.Section section) {
		NavitiaDtos.DisplayInformations info = section.displayInformations();
		String carrier = (info != null && info.commercialMode() != null && !info.commercialMode().isBlank())
				? info.commercialMode()
				: (info != null && info.network() != null ? info.network() : "SNCF");
		String serviceNumber = (info != null && info.headsign() != null && !info.headsign().isBlank())
				? info.headsign()
				: (info != null && info.label() != null ? info.label() : "");
		String origin = section.from() != null && section.from().name() != null ? section.from().name() : "";
		String destination = section.to() != null && section.to().name() != null ? section.to().name() : "";
		int minutes = Math.max(1, Math.round(section.duration() / 60.0f));
		return new TransportSegment(
				origin,
				destination,
				formatTimestamp(section.departureDateTime()),
				formatTimestamp(section.arrivalDateTime()),
				minutes,
				carrier,
				serviceNumber);
	}

	private BigDecimal estimateFare(int oneWayMinutes, int passengers, int multiplier) {
		// Open Data SNCF/Navitia does not return commercial prices: simple transparent duration-based heuristic.
		BigDecimal oneWayEstimate = BigDecimal.valueOf(18 + (oneWayMinutes * 0.24))
				.setScale(2, RoundingMode.HALF_UP);
		return oneWayEstimate
				.multiply(BigDecimal.valueOf((long) passengers * multiplier))
				.setScale(2, RoundingMode.HALF_UP);
	}

	private String formatTimestamp(String raw) {
		if (raw == null || raw.isBlank()) {
			return "";
		}
		try {
			return LocalDateTime.parse(raw, NAVITIA_DT).format(ISO_MINUTE);
		} catch (DateTimeParseException ex) {
			return raw;
		}
	}

	private static RestClient buildRestClient(NavitiaProperties properties) {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(properties.connectTimeout());
		requestFactory.setReadTimeout(properties.readTimeout());
		return RestClient.builder()
				.baseUrl(properties.baseUrl())
				.requestFactory(requestFactory)
				.build();
	}
}
