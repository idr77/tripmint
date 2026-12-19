package com.tripmint.alert;

/**
 * Extension point for delivering a price alert (ADR / OCP). The V2 implementation is in-app only
 * ({@link InAppAlertNotifier}); a future {@code EmailAlertNotifier} could implement the same
 * contract without touching the evaluation logic.
 *
 * <p><strong>Transaction contract (ADR-05):</strong> {@link #notify(PriceAlert)} is called from
 * {@link AlertEvaluationService} inside the active database transaction so that recording the
 * snapshot, updating {@code lastCheckedPrice}/{@code lastCheckedAt} and creating the alert are
 * atomic — if the notifier throws, the whole evaluation rolls back. The in-app notifier only
 * persists an entity and is therefore safe in that transaction. A future external channel (email,
 * SMS, webhook/HTTP) <strong>must not</strong> perform remote I/O inside this transaction, as it
 * would immobilize a HikariCP connection for the duration of the external latency (ADR-05).
 * External delivery must happen after commit, for example via
 * {@code @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)} or a
 * {@code TransactionSynchronization#afterCommit()} callback.
 */
public interface AlertNotifier {

	void notify(PriceAlert alert);
}
