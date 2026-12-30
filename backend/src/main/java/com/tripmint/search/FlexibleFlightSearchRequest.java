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
import java.util.List;
import java.util.Locale;

@ValidFlexibleFlightSearchRequest
public record FlexibleFlightSearchRequest(
		@NotBlank(message = "Origin airport or city IATA code is required")
		@Pattern(regexp = "^[A-Z]{3}$", message = "Origin must be a 3-letter IATA code")
		String origin,

		@NotBlank(message = "Destination airport or city IATA code is required")
		@Pattern(regexp = "^[A-Z]{3}$", message = "Destination must be a 3-letter IATA code")
		String destination,

		@NotNull(message = "Window start date is required")
		LocalDate windowStartDate,

		@NotNull(message = "Window end date is required")
		LocalDate windowEndDate,

		@Min(value = 1, message = "Stay duration must be between 1 and 30 days")
		@Max(value = 30, message = "Stay duration must be between 1 and 30 days")
		Integer stayDurationDays,

		@Min(value = 1, message = "Passengers must be at least 1")
		@Max(value = 9, message = "Passengers must be at most 9")
		Integer passengers,

		@DecimalMin(value = "0.01", message = "Maximum budget must be strictly positive")
		BigDecimal maxBudget,

		CabinClass cabinClass,

		@Min(value = 0, message = "Maximum stops must be between 0 and 3")
		@Max(value = 3, message = "Maximum stops must be between 0 and 3")
		Integer maxStops,

		List<String> alternativeOrigins) {

	public FlexibleFlightSearchRequest(
			String origin,
			String destination,
			LocalDate windowStartDate,
			LocalDate windowEndDate,
			Integer stayDurationDays,
			Integer passengers,
			BigDecimal maxBudget,
			CabinClass cabinClass,
			Integer maxStops) {
		this(
				origin,
				destination,
				windowStartDate,
				windowEndDate,
				stayDurationDays,
				passengers,
				maxBudget,
				cabinClass,
				maxStops,
				List.of());
	}

	public FlexibleFlightSearchRequest {
		origin = normalizeIata(origin);
		destination = normalizeIata(destination);
		passengers = passengers == null ? 1 : passengers;
		cabinClass = cabinClass == null ? CabinClass.ECONOMY : cabinClass;
		alternativeOrigins = FlightSearchRequest.normalizeAlternativeOrigins(alternativeOrigins, origin, destination);
	}

	public FlexibleFlightSearchRequest withOrigin(String newOrigin) {
		return new FlexibleFlightSearchRequest(
				newOrigin,
				destination,
				windowStartDate,
				windowEndDate,
				stayDurationDays,
				passengers,
				maxBudget,
				cabinClass,
				maxStops,
				List.of());
	}

	private static String normalizeIata(String value) {
		return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
	}
}
