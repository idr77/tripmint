package com.tripmint.alert;

/**
 * Domain event published inside the evaluation transaction when an in-app {@link PriceAlert} is
 * persisted. External notifiers subscribe with
 * {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} so remote HTTP I/O
 * runs only after the database commit succeeds (ADR-05).
 */
public record PriceAlertCreatedEvent(PriceAlert alert) {
}
