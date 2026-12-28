package com.tripmint.search.serpapi;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for SerpAPI Google Flights & Google Hotels live search (250 free searches/month).
 */
@ConfigurationProperties(prefix = "tripmint.serpapi")
public record SerpApiProperties(
		String baseUrl,
		String apiKey,
		Duration connectTimeout,
		Duration readTimeout) {

	public SerpApiProperties {
		if (baseUrl == null || baseUrl.isBlank()) {
			baseUrl = "https://serpapi.com";
		}
		if (apiKey == null) {
			apiKey = "";
		}
		if (connectTimeout == null || connectTimeout.isNegative() || connectTimeout.isZero()) {
			connectTimeout = Duration.ofSeconds(3);
		}
		if (readTimeout == null || readTimeout.isNegative() || readTimeout.isZero()) {
			readTimeout = Duration.ofSeconds(12);
		}
	}
}
