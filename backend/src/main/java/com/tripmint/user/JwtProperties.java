package com.tripmint.user;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tripmint.jwt")
public record JwtProperties(
		String secret,
		long expirationSeconds) {

	public JwtProperties {
		secret = secret == null ? "" : secret.trim();
		expirationSeconds = expirationSeconds <= 0 ? 86_400 : expirationSeconds;
	}
}
