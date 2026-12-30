package com.tripmint.alert;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class WebhookAlertNotifierTest {

	private static final String WEBHOOK_URL = "https://hooks.example.test/alerts";

	@Test
	void sendsStructuredJsonPayloadOnHttp200() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		AlertWebhookProperties properties = new AlertWebhookProperties(
				true, WEBHOOK_URL, "WEBHOOK", Duration.ofSeconds(2), Duration.ofSeconds(4));
		WebhookAlertNotifier notifier = new WebhookAlertNotifier(properties, builder.build());

		PriceAlert alert = sampleAlert();

		server.expect(requestTo(WEBHOOK_URL))
				.andExpect(method(HttpMethod.POST))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.channel").value("WEBHOOK"))
				.andExpect(jsonPath("$.alertId").value(42))
				.andExpect(jsonPath("$.userId").value(7))
				.andExpect(jsonPath("$.savedSearchId").value(11))
				.andExpect(jsonPath("$.observedPrice").value(89.5))
				.andExpect(jsonPath("$.targetPrice").value(100.0))
				.andExpect(jsonPath("$.currency").value("EUR"))
				.andExpect(jsonPath("$.airlineName").value("TAP Air Portugal"))
				.andExpect(jsonPath("$.departureDate").value("2027-06-15"))
				.andExpect(jsonPath("$.returnDate").value("2027-06-22"))
				.andExpect(jsonPath("$.triggeredAt").value("2026-12-30T10:00:00Z"))
				.andRespond(withSuccess());

		notifier.notify(alert);

		server.verify();
	}

	@Test
	void skipsHttpCallWhenUrlIsBlank() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		AlertWebhookProperties properties = new AlertWebhookProperties(
				true, "   ", "WEBHOOK", Duration.ofSeconds(2), Duration.ofSeconds(4));
		WebhookAlertNotifier notifier = new WebhookAlertNotifier(properties, builder.build());

		notifier.notify(sampleAlert());

		server.verify();
	}

	@Test
	void onAlertCreatedCatchesHttp500WithoutThrowing() {
		RestClient.Builder builder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		AlertWebhookProperties properties = new AlertWebhookProperties(
				true, WEBHOOK_URL, "EMAIL", Duration.ofSeconds(2), Duration.ofSeconds(4));
		WebhookAlertNotifier notifier = new WebhookAlertNotifier(properties, builder.build());

		server.expect(requestTo(WEBHOOK_URL))
				.andExpect(method(HttpMethod.POST))
				.andRespond(withServerError());

		assertThatCode(() -> notifier.onAlertCreated(new PriceAlertCreatedEvent(sampleAlert())))
				.doesNotThrowAnyException();

		server.verify();
	}

	private static PriceAlert sampleAlert() {
		PriceAlert alert = new PriceAlert(
				7L,
				11L,
				LocalDate.of(2027, 6, 15),
				LocalDate.of(2027, 6, 22),
				new BigDecimal("100.00"),
				new BigDecimal("89.50"),
				"EUR",
				"TAP Air Portugal",
				false,
				Instant.parse("2026-12-30T10:00:00Z"));
		ReflectionTestUtils.setField(alert, "id", 42L);
		return alert;
	}
}
