package com.tripmint.alert;

/**
 * Extension point for delivering a price alert (ADR / OCP). The V2 implementation is in-app only
 * ({@link InAppAlertNotifier}); a future {@code EmailAlertNotifier} could implement the same
 * contract without touching the evaluation logic.
 */
public interface AlertNotifier {

	void notify(PriceAlert alert);
}
