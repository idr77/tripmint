package com.tripmint.multimodal;

import java.math.BigDecimal;

/**
 * Rich accommodation option exposed by {@link StayProvider#listOptions} (EPIC-F8 / US-T33).
 */
public record StayOption(
		String id,
		String propertyName,
		String category,
		String neighborhood,
		BigDecimal nightlyPrice,
		int rooms,
		int nights,
		BigDecimal totalPrice,
		String currency,
		double rating,
		int reviewCount,
		boolean freeCancellation,
		String bookingUrl,
		PriceType priceType) {
}
