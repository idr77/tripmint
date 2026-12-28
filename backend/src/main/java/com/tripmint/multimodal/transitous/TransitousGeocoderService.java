package com.tripmint.multimodal.transitous;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Dynamic geocoder backed by the free Transitous (MOTIS 2) /api/v1/geocode endpoint (no API key).
 * Replaces hardcoded city/station coordinate maps with cached live lookups (US-F31 / US-T39).
 */
@Service
public class TransitousGeocoderService {

	private final RestClient restClient;
	private final TransitousProperties properties;
	private final Map<String, Optional<GeoPlace>> cache = new ConcurrentHashMap<>();

	@Autowired
	public TransitousGeocoderService(TransitousProperties properties) {
		this(buildRestClient(properties), properties);
	}

	public TransitousGeocoderService(RestClient restClient, TransitousProperties properties) {
		this.restClient = restClient;
		this.properties = properties;
	}

	public List<GeoPlace> search(String query) {
		if (query == null || query.trim().length() < 2) {
			return List.of();
		}
		String trimmed = query.trim();
		try {
			GeoPlace[] result = restClient.get()
					.uri(uriBuilder -> uriBuilder
							.path("/geocode")
							.queryParam("text", trimmed)
							.build())
					.header(HttpHeaders.USER_AGENT, properties.userAgent())
					.retrieve()
					.body(GeoPlace[].class);
			if (result == null) {
				return List.of();
			}
			return List.of(result).stream()
					.filter(p -> p.name() != null && p.lat() != null && p.lon() != null)
					.limit(8)
					.toList();
		} catch (RuntimeException ex) {
			return List.of();
		}
	}

	public Optional<String> resolveCoords(String codeOrName) {
		return resolvePlace(codeOrName).map(p -> p.lat() + "," + p.lon());
	}

	public Optional<double[]> resolveLatLon(String codeOrName) {
		return resolvePlace(codeOrName).map(p -> new double[]{p.lat(), p.lon()});
	}

	public Optional<GeoPlace> resolvePlace(String codeOrName) {
		if (codeOrName == null || codeOrName.isBlank()) {
			return Optional.empty();
		}
		String key = codeOrName.trim().toUpperCase(Locale.ROOT);
		return cache.computeIfAbsent(key, k -> search(k).stream().findFirst());
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record GeoPlace(
			String type,
			String name,
			Double lat,
			Double lon,
			String country) {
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
