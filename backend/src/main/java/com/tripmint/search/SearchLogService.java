package com.tripmint.search;

import com.tripmint.user.AuthenticatedUser;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SearchLogService {

	static final int MAX_HISTORY_ENTRIES_PER_USER = 50;

	private final SearchLogRepository searchLogRepository;

	public SearchLogService(SearchLogRepository searchLogRepository) {
		this.searchLogRepository = searchLogRepository;
	}

	@Transactional
	public SearchLog recordSearch(
			FlightSearchRequest request,
			int resultsCount,
			BigDecimal cheapestPrice,
			String provider) {
		return recordSearch(request, resultsCount, cheapestPrice, provider, resolveCurrentUserId());
	}

	@Transactional
	public SearchLog recordSearch(
			FlightSearchRequest request,
			int resultsCount,
			BigDecimal cheapestPrice,
			String provider,
			Long userId) {
		SearchLog logEntry = new SearchLog(
				userId,
				request.origin(),
				request.destination(),
				request.departureDate(),
				request.returnDate(),
				request.passengers(),
				request.maxBudget(),
				resultsCount,
				provider,
				SearchMode.FIXED,
				null,
				request.cabinClass(),
				request.maxStops(),
				cheapestPrice);
		SearchLog saved = searchLogRepository.save(logEntry);
		pruneUserHistory(userId);
		return saved;
	}

	@Transactional
	public SearchLog recordFlexibleSearch(
			FlexibleFlightSearchRequest request,
			int resultsCount,
			BigDecimal cheapestPrice,
			String provider) {
		return recordFlexibleSearch(request, resultsCount, cheapestPrice, provider, resolveCurrentUserId());
	}

	@Transactional
	public SearchLog recordFlexibleSearch(
			FlexibleFlightSearchRequest request,
			int resultsCount,
			BigDecimal cheapestPrice,
			String provider,
			Long userId) {
		SearchLog logEntry = new SearchLog(
				userId,
				request.origin(),
				request.destination(),
				request.windowStartDate(),
				request.windowEndDate(),
				request.passengers(),
				request.maxBudget(),
				resultsCount,
				provider,
				SearchMode.FLEXIBLE,
				request.stayDurationDays(),
				request.cabinClass(),
				request.maxStops(),
				cheapestPrice);
		SearchLog saved = searchLogRepository.save(logEntry);
		pruneUserHistory(userId);
		return saved;
	}

	private void pruneUserHistory(Long userId) {
		if (userId == null) {
			return;
		}
		List<SearchLog> entries = searchLogRepository.findByUserIdOrderByCreatedAtDescIdDesc(userId);
		if (entries.size() > MAX_HISTORY_ENTRIES_PER_USER) {
			searchLogRepository.deleteAllInBatch(entries.subList(MAX_HISTORY_ENTRIES_PER_USER, entries.size()));
		}
	}

	private Long resolveCurrentUserId() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
			return user.id();
		}
		return null;
	}
}
