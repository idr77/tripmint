package com.tripmint.alert;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestClient;

/**
 * External {@link AlertNotifier} delivering price alerts as JSON POST webhooks (US-F37 / US-T48).
 * Activated when {@code tripmint.alert.webhook.enabled=true}.
 *
 * <p><strong>Transaction contract (ADR-05):</strong> {@link #onAlertCreated(PriceAlertCreatedEvent)}
 * is bound to {@link TransactionPhase#AFTER_COMMIT}, guaranteeing zero remote HTTP I/O during the
 * active JDBC transaction so HikariCP connections are never held while waiting on the webhook
 * endpoint. If delivery fails after commit, the error is logged as WARN and swallowed so the
 * already-committed alert evaluation is never disrupted.
 */
@Component
@EnableConfigurationProperties(AlertWebhookProperties.class)
@ConditionalOnProperty(name = "tripmint.alert.webhook.enabled", havingValue = "true")
public class WebhookAlertNotifier implements AlertNotifier {

	private static final Logger log = LoggerFactory.getLogger(WebhookAlertNotifier.class);

	private final AlertWebhookProperties properties;
	private final RestClient restClient;

	@Autowired
	public WebhookAlertNotifier(AlertWebhookProperties properties) {
		this(properties, buildRestClient(properties));
	}

	public WebhookAlertNotifier(AlertWebhookProperties properties, RestClient restClient) {
		this.properties = properties;
		this.restClient = restClient;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onAlertCreated(PriceAlertCreatedEvent event) {
		if (event == null || event.alert() == null) {
			return;
		}
		PriceAlert alert = event.alert();
		try {
			notify(alert);
		} catch (RuntimeException ex) {
			log.warn(
					"External {} alert delivery failed after commit for alertId={}: {}",
					properties.channel(),
					alert.getId(),
					ex.getMessage(),
					ex);
		}
	}

	@Override
	public void notify(PriceAlert alert) {
		if (properties.url() == null || properties.url().isBlank()) {
			log.warn(
					"Skipping external {} alert delivery for alertId={}: webhook URL is blank",
					properties.channel(),
					alert.getId());
			return;
		}
		Map<String, Object> payload = new LinkedHashMap<>();
		payload.put("channel", properties.channel());
		payload.put("alertId", alert.getId());
		payload.put("userId", alert.getUserId());
		payload.put("savedSearchId", alert.getSavedSearchId());
		payload.put("observedPrice", alert.getObservedPrice());
		payload.put("targetPrice", alert.getTargetPrice());
		payload.put("currency", alert.getCurrency());
		payload.put("airlineName", alert.getAirlineName());
		payload.put("departureDate", alert.getDepartureDate() != null ? alert.getDepartureDate().toString() : null);
		payload.put("returnDate", alert.getReturnDate() != null ? alert.getReturnDate().toString() : null);
		payload.put("triggeredAt", alert.getTriggeredAt() != null ? alert.getTriggeredAt().toString() : null);

		restClient.post()
				.uri(properties.url())
				.contentType(MediaType.APPLICATION_JSON)
				.body(payload)
				.retrieve()
				.toBodilessEntity();
	}

	private static RestClient buildRestClient(AlertWebhookProperties properties) {
		SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
		requestFactory.setConnectTimeout(properties.connectTimeout());
		requestFactory.setReadTimeout(properties.readTimeout());
		return RestClient.builder()
				.requestFactory(requestFactory)
				.build();
	}
}
