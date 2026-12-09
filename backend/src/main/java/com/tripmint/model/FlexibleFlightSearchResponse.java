package com.tripmint.model;

import java.util.List;

public record FlexibleFlightSearchResponse(
		FlexibleSearchMeta meta,
		List<FlexibleDateSlotOffer> slots) {

	public FlexibleFlightSearchResponse {
		slots = slots == null ? List.of() : List.copyOf(slots);
	}
}
