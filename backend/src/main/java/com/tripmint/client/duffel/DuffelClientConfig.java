package com.tripmint.client.duffel;

import java.net.http.HttpClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(DuffelProperties.class)
public class DuffelClientConfig {

	public static final String DUFFEL_VERSION_HEADER = "Duffel-Version";
	public static final String DUFFEL_API_VERSION = "v2";

	@Bean("duffelRestClient")
	@ConditionalOnProperty(name = "tripmint.flight-provider.type", havingValue = "duffel")
	RestClient duffelRestClient(DuffelProperties properties) {
		if (properties.accessToken().isBlank()) {
			throw new IllegalStateException(
					"DUFFEL_ACCESS_TOKEN must be configured when tripmint.flight-provider.type=duffel");
		}

		HttpClient httpClient = HttpClient.newBuilder()
				.connectTimeout(properties.connectTimeout())
				.build();
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(properties.readTimeout());

		return configureBuilder(RestClient.builder(), properties)
				.requestFactory(requestFactory)
				.build();
	}

	static RestClient.Builder configureBuilder(RestClient.Builder builder, DuffelProperties properties) {
		return builder
				.baseUrl(properties.baseUrl())
				.defaultHeader(DUFFEL_VERSION_HEADER, DUFFEL_API_VERSION)
				.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.accessToken())
				.defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
				.defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
	}
}
