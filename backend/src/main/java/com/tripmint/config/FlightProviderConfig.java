package com.tripmint.config;

import com.tripmint.client.CachingFlightProvider;
import com.tripmint.client.FlightProvider;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
@EnableConfigurationProperties({FlightCacheProperties.class, FlexibleSearchProperties.class})
public class FlightProviderConfig {

	@Bean
	@Primary
	@ConditionalOnProperty(name = "tripmint.cache.enabled", havingValue = "true", matchIfMissing = true)
	FlightProvider cachingFlightProvider(
			@Qualifier("rawFlightProvider") FlightProvider delegate,
			FlightCacheProperties properties,
			Clock clock) {
		return new CachingFlightProvider(
				delegate,
				clock,
				properties.flightOffersTtl(),
				properties.maxEntries());
	}
}
