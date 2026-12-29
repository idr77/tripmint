package com.tripmint.alert;

import com.tripmint.common.NotFoundException;
import com.tripmint.common.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;

/**
 * Manual on-demand price check for a single saved search (US-F17 / US-T24).
 * Deliberately NOT {@code @Transactional} so provider HTTP calls never hold a JDBC connection.
 */
@Service
public class SavedSearchCheckService {

	static final Duration CHECK_COOLDOWN = Duration.ofSeconds(60);

	private final SavedSearchRepository savedSearchRepository;
	private final PriceAlertRepository priceAlertRepository;
	private final PriceMonitoringScheduler monitoringScheduler;
	private final AlertEvaluationService alertEvaluationService;
	private final Clock clock;

	public SavedSearchCheckService(
			SavedSearchRepository savedSearchRepository,
			PriceAlertRepository priceAlertRepository,
			PriceMonitoringScheduler monitoringScheduler,
			AlertEvaluationService alertEvaluationService,
			Clock clock) {
		this.savedSearchRepository = savedSearchRepository;
		this.priceAlertRepository = priceAlertRepository;
		this.monitoringScheduler = monitoringScheduler;
		this.alertEvaluationService = alertEvaluationService;
		this.clock = clock;
	}

	public SavedSearchCheckResponse checkNow(Long userId, Long savedSearchId) {
		SavedSearch saved = savedSearchRepository.findById(savedSearchId)
				.filter(search -> search.getUserId().equals(userId))
				.orElseThrow(() -> new NotFoundException("Saved search not found"));

		Instant now = clock.instant();
		if (saved.getLastCheckedAt() != null
				&& saved.getLastCheckedAt().plus(CHECK_COOLDOWN).isAfter(now)) {
			throw new TooManyRequestsException("Please wait before checking this favorite again");
		}

		long unreadBefore = priceAlertRepository.countBySavedSearchIdAndReadFalse(savedSearchId);
		EvaluationResult result = monitoringScheduler.evaluateSingle(saved);
		if (result == null) {
			return new SavedSearchCheckResponse(
					SavedSearchResponse.from(saved, unreadBefore), false, null, now);
		}

		alertEvaluationService.recordCheckAndNotify(savedSearchId, result);
		SavedSearch refreshed = savedSearchRepository.findById(savedSearchId).orElse(saved);
		long unreadAfter = priceAlertRepository.countBySavedSearchIdAndReadFalse(savedSearchId);
		return new SavedSearchCheckResponse(
				SavedSearchResponse.from(refreshed, unreadAfter),
				unreadAfter > unreadBefore,
				result.observedPrice(),
				refreshed.getLastCheckedAt() != null ? refreshed.getLastCheckedAt() : now);
	}
}
