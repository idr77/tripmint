package com.tripmint.alert;

import com.tripmint.common.CabinClass;
import com.tripmint.search.SearchMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Response shape for saved searches, enriched with the scheduler's last observation and the
 * number of unread alerts (PRD-F3 §3.3).
 */
public record SavedSearchResponse(
		Long id,
		String label,
		SearchMode searchMode,
		String origin,
		String destination,
		LocalDate departureDate,
		LocalDate returnDate,
		LocalDate windowStartDate,
		LocalDate windowEndDate,
		Integer stayDurationDays,
		int passengers,
		CabinClass cabinClass,
		Integer maxStops,
		BigDecimal targetPrice,
		boolean active,
		BigDecimal lastCheckedPrice,
		Instant lastCheckedAt,
		long unreadAlertsCount,
		Instant createdAt) {

	public static SavedSearchResponse from(SavedSearch savedSearch, long unreadAlertsCount) {
		return new SavedSearchResponse(
				savedSearch.getId(),
				savedSearch.getLabel(),
				savedSearch.getSearchMode(),
				savedSearch.getOrigin(),
				savedSearch.getDestination(),
				savedSearch.getDepartureDate(),
				savedSearch.getReturnDate(),
				savedSearch.getWindowStartDate(),
				savedSearch.getWindowEndDate(),
				savedSearch.getStayDurationDays(),
				savedSearch.getPassengers(),
				savedSearch.getCabinClass(),
				savedSearch.getMaxStops(),
				savedSearch.getTargetPrice(),
				savedSearch.isActive(),
				savedSearch.getLastCheckedPrice(),
				savedSearch.getLastCheckedAt(),
				unreadAlertsCount,
				savedSearch.getCreatedAt());
	}
}
