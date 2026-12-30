package com.tripmint.alert;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for external webhook/email/web-push alert delivery (US-F37 / US-T48).
 */
@ConfigurationProperties(prefix = "tripmint.alert.webhook")
public record AlertWebhookProperties(
		boolean enabled,
		String url,
		String channel,
		Duration connectTimeout,
		Duration readTimeout) {

	public AlertWebhookProperties {
		url = url == null ? "" : url.trim();
		channel = (channel == null || channel.isBlank()) ? "WEBHOOK" : channel.trim();
		connectTimeout = (connectTimeout == null || !connectTimeout.isPositive())
				? Duration.ofSeconds(3)
				: connectTimeout;
		readTimeout = (readTimeout == null || !readTimeout.isPositive())
				? Duration.ofSeconds(5)
				: readTimeout;
	}

	public static AlertWebhookProperties defaults() {
		return new AlertWebhookProperties(
				false, "", "WEBHOOK", Duration.ofSeconds(3), Duration.ofSeconds(5));
	}
}
