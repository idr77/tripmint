package com.tripmint.search;

import com.tripmint.common.CabinClass;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

@ValidFlightSearchRequest
public record FlightSearchRequest(
		@NotBlank(message = "Origin airport IATA code is required")
		@Pattern(regexp = "^[A-Z]{3}$", message = "Origin must be a 3-letter IATA code")
		String origin,

		@NotBlank(message = "Destination airport IATA code is required")
		@Pattern(regexp = "^[A-Z]{3}$", message = "Destination must be a 3-letter IATA code")
		String destination,

		@NotNull(message = "Departure date is required")
		LocalDate departureDate,

		LocalDate returnDate,

		@Min(value = 1, message = "Passengers must be at least 1")
		@Max(value = 9, message = "Passengers must be at most 9")
		Integer passengers,

		@DecimalMin(value = "0.01", message = "Maximum budget must be strictly positive")
		BigDecimal maxBudget,

		CabinClass cabinClass,

		@Min(value = 0, message = "Maximum stops must be between 0 and 3")
		@Max(value = 3, message = "Maximum stops must be between 0 and 3")
		Integer maxStops) {

	public FlightSearchRequest {
		origin = normalizeIata(origin);
		destination = normalizeIata(destination);
		passengers = passengers == null ? 1 : passengers;
		cabinClass = cabinClass == null ? CabinClass.ECONOMY : cabinClass;
	}

	private static String normalizeIata(String value) {
		return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
	}
}
