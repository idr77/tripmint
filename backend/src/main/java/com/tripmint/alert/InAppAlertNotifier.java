package com.tripmint.alert;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Default {@link AlertNotifier}: persists the in-app {@link PriceAlert} so it surfaces on the
 * user's alerts page. Runs inside the caller's transaction ({@link AlertEvaluationService}) and
 * publishes a {@link PriceAlertCreatedEvent} so external channels can deliver after commit
 * (ADR-05).
 */
@Component
@Primary
public class InAppAlertNotifier implements AlertNotifier {

	private final PriceAlertRepository priceAlertRepository;
	private final ApplicationEventPublisher eventPublisher;

	public InAppAlertNotifier(PriceAlertRepository priceAlertRepository) {
		this(priceAlertRepository, null);
	}

	@Autowired
	public InAppAlertNotifier(
			PriceAlertRepository priceAlertRepository,
			ApplicationEventPublisher eventPublisher) {
		this.priceAlertRepository = priceAlertRepository;
		this.eventPublisher = eventPublisher;
	}

	@Override
	public void notify(PriceAlert alert) {
		PriceAlert saved = priceAlertRepository.save(alert);
		if (eventPublisher != null) {
			eventPublisher.publishEvent(new PriceAlertCreatedEvent(saved));
		}
	}
}
