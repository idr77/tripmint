package com.tripmint.client;

import com.tripmint.model.FlightOffer;
import com.tripmint.model.FlightSearchRequest;
import java.util.List;

public interface FlightProvider {

	String providerName();

	List<FlightOffer> searchFlights(FlightSearchRequest request);
}
