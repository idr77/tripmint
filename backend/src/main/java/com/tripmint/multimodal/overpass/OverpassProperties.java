package com.tripmint.multimodal.overpass;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the free OpenStreetMap Overpass API.
 */
@ConfigurationProperties(prefix = "tripmint.overpass")
public record OverpassProperties(
		String baseUrl,
		String userAgent,
		Duration connectTimeout,
		Duration readTimeout) {

	public OverpassProperties {
		if (baseUrl == null || baseUrl.isBlank()) {
			baseUrl = "https://overpass-api.de/api/interpreter";
		}
		if (userAgent == null || userAgent.isBlank()) {
			userAgent = "TripMint/1.0 (https://github.com/idr77/tripmint)";
		}
		if (connectTimeout == null || connectTimeout.isNegative() || connectTimeout.isZero()) {
			connectTimeout = Duration.ofSeconds(3);
		}
		if (readTimeout == null || readTimeout.isNegative() || readTimeout.isZero()) {
			readTimeout = Duration.ofSeconds(10);
		}
	}
}
