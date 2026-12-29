package com.tripmint.multimodal;

import java.util.List;

/**
 * Strategy contract for multimodal transport providers (EPIC-F4 / US-T18).
 */
public interface TransportProvider {

	TransportMode mode();

	String providerName();

	List<TransportOption> search(TripCompareRequest request);
}
