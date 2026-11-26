package com.tripmint.client.duffel;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

record DuffelOfferRequestPayload(Data data) {

	@JsonInclude(JsonInclude.Include.NON_NULL)
	record Data(
			List<Slice> slices,
			List<Passenger> passengers,
			@JsonProperty("cabin_class") String cabinClass,
			@JsonProperty("max_connections") Integer maxConnections) {
	}

	record Slice(
			String origin,
			String destination,
			@JsonProperty("departure_date") String departureDate) {
	}

	record Passenger(String type) {
	}
}
