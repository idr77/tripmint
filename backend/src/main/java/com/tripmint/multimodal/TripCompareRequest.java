package com.tripmint.multimodal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record TripCompareRequest(
		@NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "must be a 3-letter IATA code") String origin,
		@NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "must be a 3-letter IATA code") String destination,
		@NotNull LocalDate departureDate,
		LocalDate returnDate,
		@Min(1) @Max(9) int passengers,
		List<TransportMode> includeModes,
		boolean includeStay,
		StayType stayType,
		StayTier stayTier,
		@DecimalMin(value = "0.01", message = "must be greater than 0") BigDecimal maxBudget,
		TripSortMode sortBy) {

	public TripCompareRequest(
			String origin,
			String destination,
			LocalDate departureDate,
			LocalDate returnDate,
			int passengers,
			List<TransportMode> includeModes,
			boolean includeStay,
			BigDecimal maxBudget,
			TripSortMode sortBy) {
		this(origin, destination, departureDate, returnDate, passengers, includeModes,
				includeStay, StayType.HOTEL, StayTier.STANDARD, maxBudget, sortBy);
	}

	public TripCompareRequest {
		origin = origin == null ? null : origin.trim().toUpperCase();
		destination = destination == null ? null : destination.trim().toUpperCase();
		includeModes = (includeModes == null || includeModes.isEmpty())
				? List.of(TransportMode.FLIGHT, TransportMode.TRAIN, TransportMode.BUS)
				: List.copyOf(includeModes);
		stayType = stayType == null ? StayType.HOTEL : stayType;
		stayTier = stayTier == null ? StayTier.STANDARD : stayTier;
		sortBy = sortBy == null ? TripSortMode.BALANCED : sortBy;
	}
}
