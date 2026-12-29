package com.tripmint.search.travelpayouts;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the Travelpayouts / Aviasales Data API v3.
 */
@ConfigurationProperties(prefix = "tripmint.travelpayouts")
public record TravelpayoutsProperties(
		String baseUrl,
		String token,
		Duration connectTimeout,
		Duration readTimeout) {

	public TravelpayoutsProperties {
		if (baseUrl == null || baseUrl.isBlank()) {
			baseUrl = "https://api.travelpayouts.com";
		}
		if (token == null) {
			token = "";
		}
		if (connectTimeout == null || connectTimeout.isNegative() || connectTimeout.isZero()) {
			connectTimeout = Duration.ofSeconds(3);
		}
		if (readTimeout == null || readTimeout.isNegative() || readTimeout.isZero()) {
			readTimeout = Duration.ofSeconds(10);
		}
	}
}
