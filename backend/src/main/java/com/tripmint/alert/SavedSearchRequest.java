package com.tripmint.alert;

import com.tripmint.common.CabinClass;
import com.tripmint.search.SearchMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

/**
 * Request body for {@code POST /api/v1/saved-searches}. Cross-field rules (V1-aligned dates
 * within 330 days and not in the past; FIXED requires {@code departureDate}; FLEXIBLE requires
 * {@code windowStartDate}/{@code windowEndDate} with {@code 1 <= slotCount <= maxSlots}) are
 * enforced by {@link SavedSearchRequestValidator}.
 */
@ValidSavedSearchRequest
public record SavedSearchRequest(
		@NotBlank(message = "Label is required")
		@Size(max = 100, message = "Label must be at most 100 characters")
		String label,

		@NotNull(message = "Search mode is required")
		SearchMode searchMode,

		@NotBlank(message = "Origin airport IATA code is required")
		@Pattern(regexp = "^[A-Z]{3}$", message = "Origin must be a 3-letter IATA code")
		String origin,

		@NotBlank(message = "Destination airport IATA code is required")
		@Pattern(regexp = "^[A-Z]{3}$", message = "Destination must be a 3-letter IATA code")
		String destination,

		LocalDate departureDate,

		LocalDate returnDate,

		LocalDate windowStartDate,

		LocalDate windowEndDate,

		@Min(value = 1, message = "Stay duration must be between 1 and 30 days")
		@Max(value = 30, message = "Stay duration must be between 1 and 30 days")
		Integer stayDurationDays,

		@Min(value = 1, message = "Passengers must be at least 1")
		@Max(value = 9, message = "Passengers must be at most 9")
		Integer passengers,

		CabinClass cabinClass,

		@Min(value = 0, message = "Maximum stops must be between 0 and 3")
		@Max(value = 3, message = "Maximum stops must be between 0 and 3")
		Integer maxStops,

		@DecimalMin(value = "0.01", message = "Target price must be strictly positive")
		BigDecimal targetPrice) {

	public SavedSearchRequest {
		origin = normalizeIata(origin);
		destination = normalizeIata(destination);
		passengers = passengers == null ? 1 : passengers;
		cabinClass = cabinClass == null ? CabinClass.ECONOMY : cabinClass;
	}

	private static String normalizeIata(String value) {
		return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
	}
}
