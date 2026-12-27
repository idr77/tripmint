package com.tripmint.search;

import com.tripmint.search.AirportSuggestion;
import java.util.List;

/**
 * Port for searching airports and cities by query string.
 */
public interface AirportProvider {

	List<AirportSuggestion> searchAirports(String query);
}
