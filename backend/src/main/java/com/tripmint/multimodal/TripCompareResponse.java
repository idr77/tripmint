package com.tripmint.multimodal;

import java.util.List;

public record TripCompareResponse(
		TripCompareMeta meta,
		List<TripCompareOptionResponse> options,
		List<StayOption> stayOptions) {

	public TripCompareResponse(TripCompareMeta meta, List<TripCompareOptionResponse> options) {
		this(meta, options, List.of());
	}
}
