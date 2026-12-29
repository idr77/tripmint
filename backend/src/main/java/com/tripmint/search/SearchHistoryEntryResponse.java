package com.tripmint.search;

import com.tripmint.common.CabinClass;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record SearchHistoryEntryResponse(
		Long id,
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
		BigDecimal maxBudget,
		BigDecimal cheapestPrice,
		int resultsCount,
		OffsetDateTime searchedAt) {

	public static SearchHistoryEntryResponse from(SearchLog log) {
		boolean flexible = log.getSearchMode() == SearchMode.FLEXIBLE;
		return new SearchHistoryEntryResponse(
				log.getId(),
				log.getSearchMode(),
				log.getOriginCode(),
				log.getDestinationCode(),
				flexible ? null : log.getDepartureDate(),
				flexible ? null : log.getReturnDate(),
				flexible ? log.getDepartureDate() : null,
				flexible ? log.getReturnDate() : null,
				flexible ? log.getStayDurationDays() : null,
				log.getPassengers(),
				log.getCabinClass(),
				log.getMaxStops(),
				log.getMaxBudget(),
				log.getCheapestPrice(),
				log.getResultsCount(),
				log.getCreatedAt());
	}
}
