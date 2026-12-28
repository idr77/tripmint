package com.tripmint.alert;

import java.math.BigDecimal;
import java.time.Instant;

public record SavedSearchCheckResponse(
		SavedSearchResponse savedSearch,
		boolean alertTriggered,
		BigDecimal observedPrice,
		Instant checkedAt) {
}
