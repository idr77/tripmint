package com.tripmint.search;

import java.util.List;

public record FlightSearchResponse(
		SearchMeta meta,
		List<FlightOffer> offers) {
}
