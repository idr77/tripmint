package com.tripmint.multimodal;

import java.util.List;

public record TripCompareResponse(
		TripCompareMeta meta,
		List<TripCompareOptionResponse> options) {
}
