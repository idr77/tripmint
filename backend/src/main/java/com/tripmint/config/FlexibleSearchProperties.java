package com.tripmint.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tripmint.flexible-search")
public record FlexibleSearchProperties(
		int maxSlots,
		Duration timeBudget) {

	public FlexibleSearchProperties {
		maxSlots = maxSlots <= 0 ? 7 : maxSlots;
		timeBudget = (timeBudget == null || timeBudget.isNegative() || timeBudget.isZero())
				? Duration.ofSeconds(25)
				: timeBudget;
	}
}
