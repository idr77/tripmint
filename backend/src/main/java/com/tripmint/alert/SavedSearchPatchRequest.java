package com.tripmint.alert;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Partial update for {@code PATCH /api/v1/saved-searches/{id}}. Only {@code label},
 * {@code targetPrice} and {@code active} may be changed; {@code null} means « leave unchanged ».
 */
public record SavedSearchPatchRequest(
		@Size(max = 100, message = "Label must be at most 100 characters")
		String label,

		@DecimalMin(value = "0.01", message = "Target price must be strictly positive")
		BigDecimal targetPrice,

		Boolean active) {
}
