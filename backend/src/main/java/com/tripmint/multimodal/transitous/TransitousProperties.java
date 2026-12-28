package com.tripmint.multimodal.transitous;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the free Transitous (MOTIS 2) routing API.
 */
@ConfigurationProperties(prefix = "tripmint.transitous")
public record TransitousProperties(
		String baseUrl,
		String userAgent,
		Duration connectTimeout,
		Duration readTimeout) {

	public TransitousProperties {
		if (baseUrl == null || baseUrl.isBlank()) {
			baseUrl = "https://api.transitous.org/api/v1";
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
