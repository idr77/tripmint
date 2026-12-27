package com.tripmint.alert;

import com.tripmint.common.NotFoundException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlertService {

	private final PriceAlertRepository priceAlertRepository;
	private final SavedSearchRepository savedSearchRepository;

	public AlertService(PriceAlertRepository priceAlertRepository, SavedSearchRepository savedSearchRepository) {
		this.priceAlertRepository = priceAlertRepository;
		this.savedSearchRepository = savedSearchRepository;
	}

	@Transactional(readOnly = true)
	public AlertListResponse list(Long userId, boolean unreadOnly) {
		List<PriceAlert> alerts = unreadOnly
				? priceAlertRepository.findByUserIdAndReadFalseOrderByTriggeredAtDesc(userId)
				: priceAlertRepository.findByUserIdOrderByTriggeredAtDesc(userId);
		long unreadCount = priceAlertRepository.countByUserIdAndReadFalse(userId);
		Map<Long, SavedSearch> searchesById = loadSavedSearches(alerts);
		List<AlertResponse> responses = alerts.stream()
				.map(alert -> AlertResponse.from(alert, searchesById.get(alert.getSavedSearchId())))
				.toList();
		return new AlertListResponse(unreadCount, responses);
	}

	@Transactional
	public AlertResponse markRead(Long userId, Long alertId) {
		PriceAlert alert = priceAlertRepository.findById(alertId)
				.filter(candidate -> candidate.getUserId().equals(userId))
				.orElseThrow(() -> new NotFoundException("Alert not found"));
		alert.setRead(true);
		SavedSearch savedSearch = savedSearchRepository.findById(alert.getSavedSearchId()).orElse(null);
		return AlertResponse.from(alert, savedSearch);
	}

	@Transactional
	public void markAllRead(Long userId) {
		priceAlertRepository.findByUserIdAndReadFalseOrderByTriggeredAtDesc(userId)
				.forEach(alert -> alert.setRead(true));
	}

	private Map<Long, SavedSearch> loadSavedSearches(List<PriceAlert> alerts) {
		if (alerts.isEmpty()) {
			return Map.of();
		}
		List<Long> ids = alerts.stream().map(PriceAlert::getSavedSearchId).distinct().toList();
		return savedSearchRepository.findAllById(ids).stream()
				.collect(Collectors.toMap(SavedSearch::getId, Function.identity()));
	}
}
