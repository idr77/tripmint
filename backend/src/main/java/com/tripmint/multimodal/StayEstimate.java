package com.tripmint.multimodal;

import java.math.BigDecimal;

public record StayEstimate(
		String label,
		String propertyName,
		String category,
		String neighborhood,
		BigDecimal nightlyPrice,
		int rooms,
		int nights,
		BigDecimal totalPrice,
		String currency) {

	public StayEstimate(String label, int nights, BigDecimal totalPrice, String currency) {
		this(label, label, "Hôtel 3*", "Centre-ville", totalPrice, 1, nights, totalPrice, currency);
	}
}
