package com.tripmint.client;

import com.tripmint.model.AirportSuggestion;
import java.util.List;

/**
 * Port for searching airports and cities by query string.
 */
public interface AirportProvider {

	List<AirportSuggestion> searchAirports(String query);
}
