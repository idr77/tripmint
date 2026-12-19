package com.tripmint.alert;

import org.springframework.stereotype.Component;

/**
 * Default {@link AlertNotifier}: persists the in-app {@link PriceAlert} so it surfaces on the
 * user's alerts page. Runs inside the caller's transaction ({@link AlertEvaluationService}).
 */
@Component
public class InAppAlertNotifier implements AlertNotifier {

	private final PriceAlertRepository priceAlertRepository;

	public InAppAlertNotifier(PriceAlertRepository priceAlertRepository) {
		this.priceAlertRepository = priceAlertRepository;
	}

	@Override
	public void notify(PriceAlert alert) {
		priceAlertRepository.save(alert);
	}
}
