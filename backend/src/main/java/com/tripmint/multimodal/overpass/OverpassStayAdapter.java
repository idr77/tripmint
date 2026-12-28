package com.tripmint.multimodal.overpass;

import com.tripmint.multimodal.PriceType;
import com.tripmint.multimodal.StayEstimate;
import com.tripmint.multimodal.StayOption;
import com.tripmint.multimodal.StayProvider;
import com.tripmint.multimodal.StubStayProvider;
import com.tripmint.multimodal.TripCompareRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Adapter querying OpenStreetMap Overpass API for real hotels/hostels/apartments (no API key).
 * Prices are estimated by tier/type ({@link PriceType#ESTIMATED}) with Booking.com deep-links.
 * Falls back transparently to {@link StubStayProvider} if the city is unknown or Overpass fails.
 */
@Component
@ConditionalOnProperty(name = "tripmint.stay-provider.type", havingValue = "overpass")
public class OverpassStayAdapter implements StayProvider {

	private static final String PROVIDER_NAME = "overpass-osm";

	private static final Map<String, double[]> CITY_CENTERS = Map.ofEntries(
			Map.entry("PAR", new double[]{48.8566, 2.3522}),
			Map.entry("CDG", new double[]{48.8566, 2.3522}),
			Map.entry("ORY", new double[]{48.8566, 2.3522}),
			Map.entry("LON", new double[]{51.5074, -0.1278}),
			Map.entry("LHR", new double[]{51.5074, -0.1278}),
			Map.entry("LGW", new double[]{51.5074, -0.1278}),
			Map.entry("LIS", new double[]{38.7223, -9.1393}),
			Map.entry("OPO", new double[]{41.1579, -8.6291}),
			Map.entry("BRU", new double[]{50.8503, 4.3517}),
			Map.entry("AMS", new double[]{52.3676, 4.9041}),
			Map.entry("MAD", new double[]{40.4168, -3.7038}),
			Map.entry("BCN", new double[]{41.3851, 2.1734}),
			Map.entry("ROM", new double[]{41.9028, 12.4964}),
			Map.entry("FCO", new double[]{41.9028, 12.4964}),
			Map.entry("MIL", new double[]{45.4642, 9.1900}),
			Map.entry("GVA", new double[]{46.2044, 6.1432}),
			Map.entry("ZRH", new double[]{47.3769, 8.5417}),
			Map.entry("BER", new double[]{52.5200, 13.4050}),
			Map.entry("MUC", new double[]{48.1351, 11.5820}),
			Map.entry("FRA", new double[]{50.1109, 8.6821}),
			Map.entry("LYS", new double[]{45.7640, 4.8357}),
			Map.entry("MRS", new double[]{43.2965, 5.3698}),
			Map.entry("NCE", new double[]{43.7102, 7.2620}),
			Map.entry("LDE", new double[]{43.2328, 0.0781}),
			Map.entry("BIQ", new double[]{43.4832, -1.5586}),
			Map.entry("MPL", new double[]{43.6108, 3.8767}),
			Map.entry("SXB", new double[]{48.5734, 7.7521}),
			Map.entry("RNS", new double[]{48.1173, -1.6778}),
			Map.entry("NTE", new double[]{47.2184, -1.5536}));

	private final RestClient restClient;
	private final OverpassProperties properties;
	private final com.tripmint.multimodal.transitous.TransitousGeocoderService geocoder;
	private final com.tripmint.search.AirportProvider airportProvider;
	private final StubStayProvider fallback = new StubStayProvider();

	@Autowired
	public OverpassStayAdapter(
			OverpassProperties properties,
			com.tripmint.multimodal.transitous.TransitousGeocoderService geocoder,
			com.tripmint.search.AirportProvider airportProvider) {
		this(buildRestClient(properties), properties, geocoder, airportProvider);
	}

	public OverpassStayAdapter(RestClient restClient, OverpassProperties properties) {
		this(restClient, properties, null, null);
	}

	public OverpassStayAdapter(
			RestClient restClient,
			OverpassProperties properties,
			com.tripmint.multimodal.transitous.TransitousGeocoderService geocoder,
			com.tripmint.search.AirportProvider airportProvider) {
		this.restClient = restClient;
		this.properties = properties;
		this.geocoder = geocoder;
		this.airportProvider = airportProvider;
	}

	@Override
	public String providerName() {
		return PROVIDER_NAME;
	}

	@Override
	public Optional<StayEstimate> estimate(TripCompareRequest request, int nights) {
		List<StayOption> options = listOptions(request, nights);
		if (options.isEmpty()) {
			return Optional.empty();
		}
		StayOption picked = options.size() > 1 ? options.get(1) : options.get(0);
		String label = nights == 1
				? picked.category() + " (1 nuit)"
				: picked.category() + " (" + nights + " nuits)";
		return Optional.of(new StayEstimate(
				label,
				picked.propertyName(),
				picked.category(),
				picked.neighborhood(),
				picked.nightlyPrice(),
				picked.rooms(),
				picked.nights(),
				picked.totalPrice(),
				picked.currency()));
	}

	@Override
	public List<StayOption> listOptions(TripCompareRequest request, int nights) {
		if (!request.includeStay() || nights <= 0) {
			return List.of();
		}
		double[] center = CITY_CENTERS.get(request.destination());
		if (center == null && geocoder != null) {
			center = geocoder.resolveLatLon(request.destination()).orElse(null);
		}
		Optional<StayEstimate> baseEstimateOpt = fallback.estimate(request, nights);
		if (center == null || baseEstimateOpt.isEmpty()) {
			return fallback.listOptions(request, nights);
		}
		StayEstimate base = baseEstimateOpt.get();
		String tourismTag = switch (request.stayType()) {
			case APARTMENT -> "apartment";
			case HOSTEL -> "hostel";
			case HOTEL -> "hotel";
		};
		String ql = String.format(
				"[out:json][timeout:8];node[tourism=%s][name](around:3500,%s,%s);out body 5;",
				tourismTag, center[0], center[1]);

		OverpassDtos.OverpassResponse response;
		try {
			response = restClient.post()
					.contentType(MediaType.APPLICATION_FORM_URLENCODED)
					.header(HttpHeaders.USER_AGENT, properties.userAgent())
					.body("data=" + URLEncoder.encode(ql, StandardCharsets.UTF_8))
					.retrieve()
					.body(OverpassDtos.OverpassResponse.class);
		} catch (RuntimeException ex) {
			return fallback.listOptions(request, nights);
		}

		if (response == null || response.elements() == null || response.elements().isEmpty()) {
			return fallback.listOptions(request, nights);
		}

		String checkin = request.departureDate().toString();
		String checkout = request.returnDate() != null
				? request.returnDate().toString()
				: request.departureDate().plusDays(nights).toString();
		double[] multipliers = {0.88, 1.0, 1.24};
		double[] ratings = {8.1, 8.6, 9.1};
		int[] reviews = {240, 510, 190};

		List<StayOption> options = new ArrayList<>();
		int idx = 0;
		for (OverpassDtos.Element el : response.elements()) {
			if (idx >= 3 || el.tags() == null) {
				break;
			}
			String name = el.tags().get("name");
			if (name == null || name.isBlank()) {
				continue;
			}
			String stars = el.tags().get("stars");
			String category = (stars != null && !stars.isBlank())
					? "Hôtel " + stars + "*"
					: base.category();
			String street = el.tags().get("addr:street");
			String suburb = el.tags().get("addr:suburb");
			String neighborhood = (suburb != null && !suburb.isBlank())
					? suburb
					: ((street != null && !street.isBlank()) ? street : base.neighborhood());

			BigDecimal nightly = base.nightlyPrice()
					.multiply(BigDecimal.valueOf(multipliers[idx]))
					.setScale(2, RoundingMode.HALF_UP);
			BigDecimal total = nightly
					.multiply(BigDecimal.valueOf((long) nights * base.rooms()))
					.setScale(2, RoundingMode.HALF_UP);
			String osmCity = el.tags().get("addr:city");
			String resolvedCity = resolveCityName(osmCity, request.destination());
			String bookingQuery = resolvedCity.isBlank()
					? name
					: (name.toLowerCase().contains(resolvedCity.toLowerCase()) ? name : name + ", " + resolvedCity);
			String bookingUrl = "https://www.booking.com/searchresults.html?ss="
					+ URLEncoder.encode(bookingQuery, StandardCharsets.UTF_8)
					+ "&checkin=" + checkin
					+ "&checkout=" + checkout
					+ "&group_adults=" + request.passengers();

			options.add(new StayOption(
					"osm-" + el.id(),
					name,
					category,
					neighborhood,
					nightly,
					base.rooms(),
					nights,
					total,
					"EUR",
					ratings[idx],
					reviews[idx],
					idx > 0,
					bookingUrl,
					PriceType.ESTIMATED));
			idx++;
		}
		return options.isEmpty() ? fallback.listOptions(request, nights) : List.copyOf(options);
	}

	private String resolveCityName(String osmCity, String destinationCode) {
		if (osmCity != null && !osmCity.isBlank()) {
			return osmCity.trim();
		}
		if (airportProvider != null && destinationCode != null && !destinationCode.isBlank()) {
			String fromAirport = airportProvider.searchAirports(destinationCode).stream()
					.filter(a -> destinationCode.equalsIgnoreCase(a.iataCode()))
					.map(com.tripmint.search.AirportSuggestion::cityName)
					.filter(c -> c != null && !c.isBlank())
					.findFirst()
					.orElse("");
			if (!fromAirport.isBlank()) {
				return fromAirport.trim();
			}
		}
		if (geocoder != null) {
			String fromGeo = geocoder.resolvePlace(destinationCode)
					.map(com.tripmint.multimodal.transitous.TransitousGeocoderService.GeoPlace::name)
					.orElse("");
			if (!fromGeo.isBlank() && !fromGeo.equalsIgnoreCase(destinationCode)) {
				return fromGeo.trim();
			}
		}
		return "";
	}

	private static RestClient buildRestClient(OverpassProperties properties) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(properties.connectTimeout());
		factory.setReadTimeout(properties.readTimeout());
		return RestClient.builder()
				.baseUrl(properties.baseUrl())
				.requestFactory(factory)
				.build();
	}
}
