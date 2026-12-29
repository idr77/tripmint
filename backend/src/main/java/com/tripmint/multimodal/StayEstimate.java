package com.tripmint.multimodal;

import java.math.BigDecimal;

public record StayEstimate(
		String label,
		int nights,
		BigDecimal totalPrice,
		String currency) {
}
