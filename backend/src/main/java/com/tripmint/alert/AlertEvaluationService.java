package com.tripmint.alert;

import com.tripmint.pricing.PriceSnapshotService;
import com.tripmint.pricing.SnapshotSource;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Atomic evaluation of a saved search after a successful provider check (PRD-F3 §4.4 step 3):
 * records a {@code SCHEDULED} price snapshot, updates {@code lastCheckedPrice}/{@code lastCheckedAt},
 * and (if under the target price and the anti-spam rule passes) creates an in-app alert.
 *
 * <p><strong>Transaction contract (ADR-05):</strong> this short {@code @Transactional} write calls
 * {@link AlertNotifier#notify(PriceAlert)} inside the transaction so snapshot, check metadata and
 * alert are atomic (a notifier failure rolls back the whole evaluation). The V2 in-app notifier is
 * DB-only and safe here; any future external notifier (email/HTTP) must be delivered after commit
 * via {@code TransactionSynchronization} or {@code @TransactionalEventListener} so no HikariCP
 * connection is held during remote I/O.
 */
@Service
public class AlertEvaluationService {

	static final Duration ANTI_SPAM_WINDOW = Duration.ofHours(24);
	static final BigDecimal FIVE_PERCENT_DROP = new BigDecimal("0.95");

	private final SavedSearchRepository savedSearchRepository;
	private final PriceAlertRepository priceAlertRepository;
	private final PriceSnapshotService priceSnapshotService;
	private final AlertNotifier alertNotifier;
	private final Clock clock;

	public AlertEvaluationService(
			SavedSearchRepository savedSearchRepository,
			PriceAlertRepository priceAlertRepository,
			PriceSnapshotService priceSnapshotService,
			AlertNotifier alertNotifier,
			Clock clock) {
		this.savedSearchRepository = savedSearchRepository;
		this.priceAlertRepository = priceAlertRepository;
		this.priceSnapshotService = priceSnapshotService;
		this.alertNotifier = alertNotifier;
		this.clock = clock;
	}

	@Transactional
	public void recordCheckAndNotify(Long savedSearchId, EvaluationResult result) {
		SavedSearch savedSearch = savedSearchRepository.findById(savedSearchId)
				.orElseThrow(() -> new IllegalStateException("Saved search not found: " + savedSearchId));

		priceSnapshotService.recordSnapshot(
				savedSearch.getOrigin(),
				savedSearch.getDestination(),
				result.departureDate(),
				result.returnDate(),
				savedSearch.getCabinClass(),
				result.observedPrice(),
				result.currency(),
				result.provider(),
				SnapshotSource.SCHEDULED);

		savedSearch.setLastCheckedPrice(result.observedPrice());
		savedSearch.setLastCheckedAt(clock.instant());

		maybeNotify(savedSearch, result);
	}

	private void maybeNotify(SavedSearch savedSearch, EvaluationResult result) {
		BigDecimal targetPrice = savedSearch.getTargetPrice();
		if (targetPrice == null || result.observedPrice().compareTo(targetPrice) > 0) {
			return;
		}
		if (!shouldNotify(savedSearch.getId(), result.observedPrice())) {
			return;
		}
		alertNotifier.notify(new PriceAlert(
				savedSearch.getUserId(),
				savedSearch.getId(),
				result.departureDate(),
				result.returnDate(),
				targetPrice,
				result.observedPrice(),
				result.currency(),
				result.airlineName(),
				false,
				clock.instant()));
	}

	private boolean shouldNotify(Long savedSearchId, BigDecimal observedPrice) {
		PriceAlert latest = priceAlertRepository.findTopBySavedSearchIdOrderByTriggeredAtDesc(savedSearchId)
				.orElse(null);
		if (latest == null || latest.getTriggeredAt().isBefore(clock.instant().minus(ANTI_SPAM_WINDOW))) {
			return true;
		}
		BigDecimal dropThreshold = latest.getObservedPrice().multiply(FIVE_PERCENT_DROP);
		return observedPrice.compareTo(dropThreshold) <= 0;
	}
}
