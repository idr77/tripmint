package com.tripmint.alert;

import com.tripmint.common.NotFoundException;
import com.tripmint.search.SearchMode;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SavedSearchService {

	static final int MAX_SAVED_SEARCHES = 20;

	private final SavedSearchRepository savedSearchRepository;
	private final PriceAlertRepository priceAlertRepository;
	private final Clock clock;

	public SavedSearchService(
			SavedSearchRepository savedSearchRepository,
			PriceAlertRepository priceAlertRepository,
			Clock clock) {
		this.savedSearchRepository = savedSearchRepository;
		this.priceAlertRepository = priceAlertRepository;
		this.clock = clock;
	}

	@Transactional
	public SavedSearchResponse create(Long userId, SavedSearchRequest request) {
		if (savedSearchRepository.countByUserId(userId) >= MAX_SAVED_SEARCHES) {
			throw new IllegalArgumentException("Maximum number of saved searches (20) reached");
		}
		boolean fixed = request.searchMode() == SearchMode.FIXED;
		SavedSearch saved = new SavedSearch(
				userId,
				request.label().trim(),
				request.searchMode(),
				request.origin(),
				request.destination(),
				fixed ? request.departureDate() : null,
				fixed ? request.returnDate() : null,
				fixed ? null : request.windowStartDate(),
				fixed ? null : request.windowEndDate(),
				fixed ? null : request.stayDurationDays(),
				request.passengers(),
				request.cabinClass(),
				request.maxStops(),
				request.targetPrice(),
				clock.instant());
		return SavedSearchResponse.from(savedSearchRepository.save(saved), 0);
	}

	@Transactional(readOnly = true)
	public List<SavedSearchResponse> list(Long userId) {
		List<SavedSearch> searches = savedSearchRepository.findByUserIdOrderByCreatedAtDesc(userId);
		if (searches.isEmpty()) {
			return List.of();
		}
		Map<Long, Long> unreadCounts = priceAlertRepository.countUnreadBySavedSearchIds(
						searches.stream().map(SavedSearch::getId).toList())
				.stream()
				.collect(Collectors.toMap(
						PriceAlertRepository.UnreadCountRow::getSavedSearchId,
						PriceAlertRepository.UnreadCountRow::getUnreadCount));
		return searches.stream()
				.map(search -> SavedSearchResponse.from(
						search, unreadCounts.getOrDefault(search.getId(), 0L)))
				.toList();
	}

	@Transactional
	public SavedSearchResponse patch(Long userId, Long id, SavedSearchPatchRequest request) {
		SavedSearch saved = requireOwned(userId, id);
		if (request.label() != null) {
			saved.setLabel(request.label().trim());
		}
		if (request.targetPrice() != null) {
			saved.setTargetPrice(request.targetPrice());
		}
		if (request.active() != null) {
			saved.setActive(request.active());
		}
		long unreadCount = priceAlertRepository.countBySavedSearchIdAndReadFalse(id);
		return SavedSearchResponse.from(saved, unreadCount);
	}

	@Transactional
	public void delete(Long userId, Long id) {
		SavedSearch saved = requireOwned(userId, id);
		savedSearchRepository.delete(saved);
	}

	/** Scheduler: bounded batch of active saved searches (never checked first, then least recently checked). */
	@Transactional(readOnly = true)
	public List<SavedSearch> findActiveBatch(int limit) {
		return savedSearchRepository.findActiveBatchOrderByLastChecked(PageRequest.of(0, limit));
	}

	/** Scheduler: deactivate an expired saved search so it is no longer polled. */
	@Transactional
	public void deactivate(Long id) {
		savedSearchRepository.findById(id).ifPresent(search -> search.setActive(false));
	}

	private SavedSearch requireOwned(Long userId, Long id) {
		return savedSearchRepository.findById(id)
				.filter(search -> search.getUserId().equals(userId))
				.orElseThrow(() -> new NotFoundException("Saved search not found"));
	}
}
