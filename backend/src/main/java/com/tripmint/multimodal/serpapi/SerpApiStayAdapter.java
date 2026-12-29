package com.tripmint.multimodal.serpapi;

import com.tripmint.multimodal.PriceType;
import com.tripmint.multimodal.StayEstimate;
import com.tripmint.multimodal.StayOption;
import com.tripmint.multimodal.StayProvider;
import com.tripmint.multimodal.StayTier;
import com.tripmint.multimodal.StayType;
import com.tripmint.multimodal.TripCompareRequest;
import com.tripmint.multimodal.overpass.OverpassProperties;
import com.tripmint.multimodal.overpass.OverpassStayAdapter;
import com.tripmint.multimodal.transitous.TransitousGeocoderService;
import com.tripmint.search.AirportProvider;
import com.tripmint.search.AirportSuggestion;
import com.tripmint.search.serpapi.SerpApiProperties;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Live accommodation adapter powered by SerpAPI Google Hotels ({@code engine=google_hotels}) (US-F32 / US-T42).
 *
 * <p>Uses a thread-safe 30-minute in-memory TTL cache to preserve the free-tier monthly quota and
 * falls back transparently to {@link OverpassStayAdapter} (then {@code StubStayProvider}) on
 * missing API key, quota exhaustion, timeout or empty results.
 */
@Component
@ConditionalOnProperty(name = "tripmint.stay-provider.type", havingValue = "serpapi")
public class SerpApiStayAdapter implements StayProvider {

	private static final Logger log = LoggerFactory.getLogger(SerpApiStayAdapter.class);
	private static final String PROVIDER_NAME = "serpapi-google-hotels";
	private static final int MAX_OPTIONS = 5;
	private static final int MAX_CACHE_ENTRIES = 200;
	private static final Duration CACHE_TTL = Duration.ofMinutes(30);

	private final RestClient restClient;
	private final SerpApiProperties properties;
	private final StayProvider fallback;
	private final TransitousGeocoderService geocoder;
	private final AirportProvider airportProvider;
	private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

	@Autowired
	public SerpApiStayAdapter(
			SerpApiProperties properties,
			OverpassProperties overpassProperties,
			TransitousGeocoderService geocoder,
			AirportProvider airportProvider) {
		this(
				buildRestClient(properties),
				properties,
				new OverpassStayAdapter(overpassProperties, geocoder, airportProvider),
				geocoder,
				airportProvider);
	}

	public SerpApiStayAdapter(
			RestClient restClient,
			SerpApiProperties properties,
			StayProvider fallback,
			TransitousGeocoderService geocoder,
			AirportProvider airportProvider) {
		this.restClient = restClient;
		this.properties = properties;
		this.fallback = fallback;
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
		StayOption picked = options.size() > 1 ? options.get(1) : options.getFirst();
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
		if (properties.apiKey() == null || properties.apiKey().isBlank()) {
			return fallback.listOptions(request, nights);
		}

		String checkin = request.departureDate().toString();
		String checkout = request.returnDate() != null
				? request.returnDate().toString()
				: request.departureDate().plusDays(nights).toString();

		String cacheKey = buildCacheKey(request, checkin, checkout);
		CacheEntry cached = cache.get(cacheKey);
		if (cached != null && !cached.isExpired()) {
			return cached.options();
		}

		String cityName = resolveCityName(request.destination());
		String query = buildQuery(cityName, request.stayType());

		SerpApiHotelsDtos.HotelsResponse response;
		try {
			response = restClient.get()
					.uri(uriBuilder -> {
						var builder = uriBuilder.path("/search.json")
								.queryParam("engine", "google_hotels")
								.queryParam("q", query)
								.queryParam("check_in_date", checkin)
								.queryParam("check_out_date", checkout)
								.queryParam("adults", request.passengers())
								.queryParam("currency", "EUR")
								.queryParam("hl", "fr")
								.queryParam("gl", "fr")
								.queryParam("api_key", properties.apiKey());
						if (request.stayType() == StayType.APARTMENT) {
							builder.queryParam("vacation_rentals", "true");
						}
						if (request.stayTier() == StayTier.BUDGET) {
							builder.queryParam("sort_by", "3");
						} else if (request.stayTier() == StayTier.COMFORT && request.stayType() == StayType.HOTEL) {
							builder.queryParam("hotel_class", "4,5");
						}
						return builder.build();
					})
					.retrieve()
					.body(SerpApiHotelsDtos.HotelsResponse.class);
		} catch (RuntimeException ex) {
			log.warn("SerpAPI Google Hotels failed for {} ({} -> {}), falling back to {}: {}",
					request.destination(), checkin, checkout, fallback.providerName(), ex.getMessage());
			return fallback.listOptions(request, nights);
		}

		if (response == null || response.properties() == null || response.properties().isEmpty()) {
			log.info("SerpAPI Google Hotels returned no properties for {} ({}), falling back to {}",
					request.destination(), response != null ? response.error() : "null", fallback.providerName());
			return fallback.listOptions(request, nights);
		}

		String searchFallbackUrl = response.searchMetadata() != null
				&& response.searchMetadata().googleHotelsUrl() != null
				&& !response.searchMetadata().googleHotelsUrl().isBlank()
				? response.searchMetadata().googleHotelsUrl()
				: null;

		int rooms = switch (request.stayType()) {
			case APARTMENT -> (int) Math.ceil(request.passengers() / 4.0);
			case HOSTEL -> request.passengers();
			case HOTEL -> (int) Math.ceil(request.passengers() / 2.0);
		};

		List<StayOption> mapped = new ArrayList<>();
		int index = 0;
		for (SerpApiHotelsDtos.HotelProperty prop : response.properties()) {
			if (prop == null || prop.name() == null || prop.name().isBlank()) {
				continue;
			}
			BigDecimal nightly = extractRate(prop.ratePerNight());
			BigDecimal total = extractRate(prop.totalRate());
			if (nightly == null && total == null) {
				continue;
			}
			if (nightly == null) {
				nightly = total.divide(BigDecimal.valueOf(nights), 2, RoundingMode.HALF_UP);
			}
			if (total == null) {
				total = nightly.multiply(BigDecimal.valueOf(nights)).setScale(2, RoundingMode.HALF_UP);
			}

			String category = resolveCategory(prop, request.stayType());
			String neighborhood = resolveNeighborhood(prop, cityName);
			double rating10 = prop.overallRating() != null
					? Math.min(10.0, Math.round(prop.overallRating() * 20.0) / 10.0)
					: 8.0;
			int reviewCount = prop.reviews() != null && prop.reviews() > 0 ? prop.reviews() : 0;
			boolean freeCancel = Boolean.TRUE.equals(prop.freeCancellation()) || hasFreeCancellationAmenity(prop);
			String bookingUrl = resolveBookingUrl(prop, cityName, checkin, checkout, request.passengers(), searchFallbackUrl);

			index++;
			mapped.add(new StayOption(
					"serpapi-hotel-" + index,
					prop.name().trim(),
					category,
					neighborhood,
					nightly.setScale(2, RoundingMode.HALF_UP),
					rooms,
					nights,
					total.setScale(2, RoundingMode.HALF_UP),
					"EUR",
					rating10,
					reviewCount,
					freeCancel,
					bookingUrl,
					PriceType.LIVE));
		}

		if (mapped.isEmpty()) {
			return fallback.listOptions(request, nights);
		}

		List<StayOption> result = mapped.stream()
				.sorted(Comparator.comparing(StayOption::totalPrice))
				.limit(MAX_OPTIONS)
				.toList();

		if (cache.size() >= MAX_CACHE_ENTRIES) {
			cache.clear();
		}
		cache.put(cacheKey, new CacheEntry(result, Instant.now().plus(CACHE_TTL)));
		return result;
	}

	private static BigDecimal extractRate(SerpApiHotelsDtos.Rate rate) {
		if (rate == null) {
			return null;
		}
		if (rate.extractedLowest() != null && rate.extractedLowest().compareTo(BigDecimal.ZERO) > 0) {
			return rate.extractedLowest();
		}
		if (rate.extractedBeforeTaxesFees() != null
				&& rate.extractedBeforeTaxesFees().compareTo(BigDecimal.ZERO) > 0) {
			return rate.extractedBeforeTaxesFees();
		}
		return null;
	}

	private static String buildQuery(String cityName, StayType stayType) {
		return switch (stayType) {
			case APARTMENT -> "Apartments " + cityName;
			case HOSTEL -> "Hostels " + cityName;
			case HOTEL -> "Hotels " + cityName;
		};
	}

	private static String resolveCategory(SerpApiHotelsDtos.HotelProperty prop, StayType stayType) {
		if (prop.extractedHotelClass() != null && prop.extractedHotelClass() > 0) {
			return "Hôtel " + prop.extractedHotelClass() + "*";
		}
		if (prop.hotelClass() != null && !prop.hotelClass().isBlank()) {
			return prop.hotelClass().trim();
		}
		return switch (stayType) {
			case APARTMENT -> "Appartement";
			case HOSTEL -> "Auberge";
			case HOTEL -> "Hôtel";
		};
	}

	private static String resolveNeighborhood(SerpApiHotelsDtos.HotelProperty prop, String cityName) {
		if (prop.nearbyPlaces() != null && !prop.nearbyPlaces().isEmpty()) {
			String place = prop.nearbyPlaces().getFirst().name();
			if (place != null && !place.isBlank()) {
				return "Près de " + place.trim();
			}
		}
		return cityName.isBlank() ? "Centre-ville" : cityName;
	}

	private static boolean hasFreeCancellationAmenity(SerpApiHotelsDtos.HotelProperty prop) {
		if (prop.amenities() == null) {
			return false;
		}
		return prop.amenities().stream()
				.filter(a -> a != null)
				.anyMatch(a -> a.toLowerCase().contains("free cancellation")
						|| a.toLowerCase().contains("annulation gratuite"));
	}

	private static String resolveBookingUrl(
			SerpApiHotelsDtos.HotelProperty prop,
			String cityName,
			String checkin,
			String checkout,
			int passengers,
			String searchFallbackUrl) {
		if (prop.link() != null && !prop.link().isBlank()) {
			return prop.link().trim();
		}
		if (searchFallbackUrl != null) {
			return searchFallbackUrl;
		}
		String query = cityName.isBlank()
				? prop.name()
				: (prop.name().toLowerCase().contains(cityName.toLowerCase())
						? prop.name()
						: prop.name() + ", " + cityName);
		return "https://www.booking.com/searchresults.html?ss="
				+ URLEncoder.encode(query, StandardCharsets.UTF_8)
				+ "&checkin=" + checkin
				+ "&checkout=" + checkout
				+ "&group_adults=" + passengers;
	}

	private String resolveCityName(String destinationCode) {
		if (destinationCode == null || destinationCode.isBlank()) {
			return "";
		}
		if (airportProvider != null) {
			String fromAirport = airportProvider.searchAirports(destinationCode).stream()
					.filter(a -> destinationCode.equalsIgnoreCase(a.iataCode()))
					.map(AirportSuggestion::cityName)
					.filter(c -> c != null && !c.isBlank())
					.findFirst()
					.orElse("");
			if (!fromAirport.isBlank()) {
				return fromAirport.trim();
			}
		}
		if (geocoder != null) {
			String fromGeo = geocoder.resolvePlace(destinationCode)
					.map(TransitousGeocoderService.GeoPlace::name)
					.orElse("");
			if (!fromGeo.isBlank() && !fromGeo.equalsIgnoreCase(destinationCode)) {
				return fromGeo.trim();
			}
		}
		return destinationCode.trim();
	}

	private static String buildCacheKey(TripCompareRequest request, String checkin, String checkout) {
		return request.destination()
				+ "|" + checkin
				+ "|" + checkout
				+ "|" + request.passengers()
				+ "|" + request.stayType()
				+ "|" + request.stayTier();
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

	private record CacheEntry(List<StayOption> options, Instant expiresAt) {
		boolean isExpired() {
			return Instant.now().isAfter(expiresAt);
		}
	}
}
