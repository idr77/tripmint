package com.tripmint.multimodal;

import java.util.List;
import java.util.Optional;

/**
 * Strategy contract for accommodation cost estimation and multi-offer selection (EPIC-F4 / EPIC-F8).
 */
public interface StayProvider {

	String providerName();

	Optional<StayEstimate> estimate(TripCompareRequest request, int nights);

	default List<StayOption> listOptions(TripCompareRequest request, int nights) {
		return estimate(request, nights)
				.map(est -> List.of(new StayOption(
						providerName() + "-default",
						est.propertyName(),
						est.category(),
						est.neighborhood(),
						est.nightlyPrice(),
						est.rooms(),
						est.nights(),
						est.totalPrice(),
						est.currency(),
						8.2,
						120,
						true,
						"",
						PriceType.DEMO)))
				.orElse(List.of());
	}
}
