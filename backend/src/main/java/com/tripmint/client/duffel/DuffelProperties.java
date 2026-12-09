package com.tripmint.client.duffel;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tripmint.duffel")
public record DuffelProperties(
		String baseUrl,
		String accessToken,
		Duration connectTimeout,
		Duration readTimeout,
		int supplierTimeoutMs) {

	public DuffelProperties {
		baseUrl = (baseUrl == null || baseUrl.isBlank()) ? "https://api.duffel.com" : baseUrl;
		accessToken = accessToken == null ? "" : accessToken.trim();
		connectTimeout = connectTimeout == null ? Duration.ofSeconds(3) : connectTimeout;
		readTimeout = readTimeout == null ? Duration.ofSeconds(12) : readTimeout;
		supplierTimeoutMs = supplierTimeoutMs <= 0 ? 10_000 : supplierTimeoutMs;
	}
}
