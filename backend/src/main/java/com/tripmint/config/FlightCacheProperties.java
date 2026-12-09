package com.tripmint.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tripmint.cache")
public record FlightCacheProperties(
		boolean enabled,
		Duration flightOffersTtl,
		int maxEntries) {

	public FlightCacheProperties {
		flightOffersTtl = (flightOffersTtl == null || flightOffersTtl.isNegative() || flightOffersTtl.isZero())
				? Duration.ofMinutes(10)
				: flightOffersTtl;
		maxEntries = maxEntries <= 0 ? 200 : maxEntries;
	}
}
