package com.tripmint.service;

import com.tripmint.client.AirportProvider;
import com.tripmint.model.AirportSuggestion;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Service handling airport and city autocomplete queries.
 */
@Service
public class AirportService {

	private static final int MIN_QUERY_LENGTH = 2;

	private final AirportProvider airportProvider;

	public AirportService(AirportProvider airportProvider) {
		this.airportProvider = airportProvider;
	}

	public List<AirportSuggestion> searchAirports(String query) {
		if (query == null || query.trim().length() < MIN_QUERY_LENGTH) {
			return List.of();
		}
		return airportProvider.searchAirports(query.trim());
	}
}
