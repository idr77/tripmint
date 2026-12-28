package com.tripmint.multimodal;

import java.util.List;
import java.util.Optional;

/**
 * Builds safe external deep-links to partner booking sites (EPIC-F5 / US-F16 / US-T23).
 */
public interface BookingLinkBuilder {

	List<BookingLink> buildLinks(
			TripCompareRequest request,
			TransportOption option,
			Optional<StayEstimate> stayEstimate);
}
