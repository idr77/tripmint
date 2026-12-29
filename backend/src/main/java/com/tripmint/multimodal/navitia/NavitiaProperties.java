package com.tripmint.multimodal.navitia;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tripmint.navitia")
public record NavitiaProperties(
		String baseUrl,
		String apiKey,
		Duration connectTimeout,
		Duration readTimeout) {

	public NavitiaProperties {
		baseUrl = (baseUrl == null || baseUrl.isBlank()) ? "https://api.sncf.com/v1" : baseUrl.trim();
		apiKey = apiKey == null ? "" : apiKey.trim();
		connectTimeout = connectTimeout == null ? Duration.ofSeconds(3) : connectTimeout;
		readTimeout = readTimeout == null ? Duration.ofSeconds(8) : readTimeout;
	}
}
