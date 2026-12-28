package com.tripmint.multimodal;

import java.util.Optional;

/**
 * Strategy contract for accommodation cost estimation (EPIC-F4 / US-T18).
 */
public interface StayProvider {

	String providerName();

	Optional<StayEstimate> estimate(TripCompareRequest request, int nights);
}
