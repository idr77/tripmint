package com.tripmint.model;

import java.util.List;

public record FlightSearchResponse(
		SearchMeta meta,
		List<FlightOffer> offers) {
}
