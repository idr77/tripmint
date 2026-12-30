package com.tripmint.discover;

import com.tripmint.multimodal.TransportMode;
import com.tripmint.multimodal.TripSortMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DiscoverRequest(
		@NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "must be a 3-letter IATA code") String origin,
		@NotNull LocalDate departureDate,
		LocalDate returnDate,
		@Min(1) @Max(9) int passengers,
		@NotNull @DecimalMin(value = "1.00", message = "must be at least 1.00") BigDecimal maxBudget,
		List<TransportMode> includeModes,
		boolean includeStay,
		TripSortMode sortBy) {

	public DiscoverRequest {
		origin = origin == null ? null : origin.trim().toUpperCase();
		passengers = passengers <= 0 ? 1 : passengers;
		includeModes = (includeModes == null || includeModes.isEmpty())
				? List.of(TransportMode.FLIGHT, TransportMode.TRAIN, TransportMode.BUS)
				: List.copyOf(includeModes);
		sortBy = sortBy == null ? TripSortMode.CHEAPEST : sortBy;
	}
}
