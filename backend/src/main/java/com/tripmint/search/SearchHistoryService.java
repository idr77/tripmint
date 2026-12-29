package com.tripmint.search;

import com.tripmint.common.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SearchHistoryService {

	private final SearchLogRepository searchLogRepository;

	public SearchHistoryService(SearchLogRepository searchLogRepository) {
		this.searchLogRepository = searchLogRepository;
	}

	@Transactional(readOnly = true)
	public SearchHistoryResponse list(Long userId) {
		List<SearchHistoryEntryResponse> entries = searchLogRepository
				.findTop50ByUserIdOrderByCreatedAtDescIdDesc(userId)
				.stream()
				.map(SearchHistoryEntryResponse::from)
				.toList();
		return new SearchHistoryResponse(entries);
	}

	@Transactional
	public void delete(Long userId, Long entryId) {
		SearchLog entry = searchLogRepository.findByIdAndUserId(entryId, userId)
				.orElseThrow(() -> new NotFoundException("Search history entry not found"));
		searchLogRepository.delete(entry);
	}

	@Transactional
	public void clearAll(Long userId) {
		searchLogRepository.deleteByUserId(userId);
	}
}
