package com.tripmint.search;

import com.tripmint.search.FlexibleFlightSearchRequest;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.SearchLog;
import com.tripmint.search.SearchMode;
import com.tripmint.search.SearchLogRepository;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SearchLogService {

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
		SearchLog logEntry = new SearchLog(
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
				cheapestPrice);
		return searchLogRepository.save(logEntry);
	}

	@Transactional
	public SearchLog recordFlexibleSearch(
			FlexibleFlightSearchRequest request,
			int resultsCount,
			BigDecimal cheapestPrice,
			String provider) {
		SearchLog logEntry = new SearchLog(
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
				cheapestPrice);
		return searchLogRepository.save(logEntry);
	}
}
