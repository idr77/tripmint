package com.tripmint.service;

import com.tripmint.model.FlightSearchRequest;
import com.tripmint.model.SearchLog;
import com.tripmint.repository.SearchLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SearchLogService {

	private final SearchLogRepository searchLogRepository;

	public SearchLogService(SearchLogRepository searchLogRepository) {
		this.searchLogRepository = searchLogRepository;
	}

	@Transactional
	public SearchLog recordSearch(FlightSearchRequest request, int resultsCount, String provider) {
		SearchLog logEntry = new SearchLog(
				request.origin(),
				request.destination(),
				request.departureDate(),
				request.returnDate(),
				request.passengers(),
				request.maxBudget(),
				resultsCount,
				provider);
		return searchLogRepository.save(logEntry);
	}
}
