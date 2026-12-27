package com.tripmint.alert;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Response shape for a single in-app alert (PRD-F3 §3.4). The {@code read} JSON property maps
 * to the {@code is_read} column; {@code savedSearchLabel}/{@code origin}/{@code destination} are
 * joined from the owning saved search.
 */
public record AlertResponse(
		Long id,
		Long savedSearchId,
		String savedSearchLabel,
		String origin,
		String destination,
		LocalDate departureDate,
		LocalDate returnDate,
		BigDecimal targetPrice,
		BigDecimal observedPrice,
		String currency,
		String airlineName,
		boolean read,
		Instant triggeredAt) {

	public static AlertResponse from(PriceAlert alert, SavedSearch savedSearch) {
		return new AlertResponse(
				alert.getId(),
				alert.getSavedSearchId(),
				savedSearch == null ? null : savedSearch.getLabel(),
				savedSearch == null ? null : savedSearch.getOrigin(),
				savedSearch == null ? null : savedSearch.getDestination(),
				alert.getDepartureDate(),
				alert.getReturnDate(),
				alert.getTargetPrice(),
				alert.getObservedPrice(),
				alert.getCurrency(),
				alert.getAirlineName(),
				alert.isRead(),
				alert.getTriggeredAt());
	}
}
