package com.tripmint.multimodal;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Concurrency bounds for multimodal provider fan-out (EPIC-T6 / US-T19).
 */
@ConfigurationProperties(prefix = "tripmint.multimodal")
public record TripCompareProperties(
		int maxConcurrency,
		Duration providerTimeout) {

	public TripCompareProperties {
		if (maxConcurrency <= 0) {
			maxConcurrency = 4;
		}
		if (providerTimeout == null || providerTimeout.isNegative() || providerTimeout.isZero()) {
			providerTimeout = Duration.ofSeconds(5);
		}
	}

	public static TripCompareProperties defaults() {
		return new TripCompareProperties(4, Duration.ofSeconds(5));
	}
}
