package com.tripmint.client.duffel;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
record DuffelOfferResponsePayload(Data data) {

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Data(String id, List<Offer> offers) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Offer(
			String id,
			@JsonProperty("total_amount") String totalAmount,
			@JsonProperty("total_currency") String totalCurrency,
			@JsonProperty("expires_at") String expiresAt,
			Carrier owner,
			List<Slice> slices) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Slice(
			Place origin,
			Place destination,
			String duration,
			List<Segment> segments) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Segment(
			Place origin,
			Place destination,
			@JsonProperty("departing_at") String departingAt,
			@JsonProperty("arriving_at") String arrivingAt,
			String duration,
			@JsonProperty("marketing_carrier") Carrier marketingCarrier,
			@JsonProperty("marketing_carrier_flight_number") String marketingCarrierFlightNumber,
			@JsonProperty("operating_carrier") Carrier operatingCarrier) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Place(
			@JsonProperty("iata_code") String iataCode,
			String name) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Carrier(
			@JsonProperty("iata_code") String iataCode,
			String name) {
	}
}
