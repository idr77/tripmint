package com.tripmint.search;

import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightSearchRequest;
import java.util.List;

public interface FlightProvider {

	String providerName();

	List<FlightOffer> searchFlights(FlightSearchRequest request);
}
