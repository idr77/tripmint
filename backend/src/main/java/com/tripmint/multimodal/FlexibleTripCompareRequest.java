package com.tripmint.multimodal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public record FlexibleTripCompareRequest(
		@NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "must be a 3-letter IATA code") String origin,
		@NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "must be a 3-letter IATA code") String destination,
		@NotNull LocalDate windowStartDate,
		@NotNull LocalDate windowEndDate,
		@Min(1) @Max(30) Integer stayDurationDays,
		@Min(1) @Max(9) int passengers,
		List<TransportMode> includeModes,
		boolean includeStay,
		StayType stayType,
		StayTier stayTier,
		@DecimalMin(value = "0.01", message = "must be greater than 0") BigDecimal maxBudget,
		TripSortMode sortBy,
		List<String> alternativeOrigins) {

	public FlexibleTripCompareRequest {
		origin = origin == null ? null : origin.trim().toUpperCase();
		destination = destination == null ? null : destination.trim().toUpperCase();
		includeModes = (includeModes == null || includeModes.isEmpty())
				? List.of(TransportMode.FLIGHT, TransportMode.TRAIN, TransportMode.BUS)
				: List.copyOf(includeModes);
		stayType = stayType == null ? StayType.HOTEL : stayType;
		stayTier = stayTier == null ? StayTier.STANDARD : stayTier;
		sortBy = sortBy == null ? TripSortMode.BALANCED : sortBy;
		Set<String> normalizedAlts = new LinkedHashSet<>();
		if (alternativeOrigins != null) {
			for (String code : alternativeOrigins) {
				if (code == null) {
					continue;
				}
				String trimmed = code.trim().toUpperCase();
				if (trimmed.matches("^[A-Z]{3}$")
						&& !trimmed.equals(origin)
						&& !trimmed.equals(destination)) {
					normalizedAlts.add(trimmed);
				}
				if (normalizedAlts.size() >= 3) {
					break;
				}
			}
		}
		alternativeOrigins = List.copyOf(normalizedAlts);
	}
}
