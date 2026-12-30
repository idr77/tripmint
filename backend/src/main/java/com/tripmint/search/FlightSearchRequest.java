package com.tripmint.search;

import com.tripmint.common.CabinClass;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@ValidFlightSearchRequest
public record FlightSearchRequest(
		@NotBlank(message = "Origin airport IATA code is required")
		@jakarta.validation.constraints.Pattern(regexp = "^[A-Z]{3}$", message = "Origin must be a 3-letter IATA code")
		String origin,

		@NotBlank(message = "Destination airport IATA code is required")
		@jakarta.validation.constraints.Pattern(regexp = "^[A-Z]{3}$", message = "Destination must be a 3-letter IATA code")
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
		Integer maxStops,

		List<String> alternativeOrigins) {

	static final int MAX_ALTERNATIVE_ORIGINS = 3;
	private static final Pattern IATA_PATTERN = Pattern.compile("^[A-Z]{3}$");

	public FlightSearchRequest(
			String origin,
			String destination,
			LocalDate departureDate,
			LocalDate returnDate,
			Integer passengers,
			BigDecimal maxBudget,
			CabinClass cabinClass,
			Integer maxStops) {
		this(origin, destination, departureDate, returnDate, passengers, maxBudget, cabinClass, maxStops, List.of());
	}

	public FlightSearchRequest {
		origin = normalizeIata(origin);
		destination = normalizeIata(destination);
		passengers = passengers == null ? 1 : passengers;
		cabinClass = cabinClass == null ? CabinClass.ECONOMY : cabinClass;
		alternativeOrigins = normalizeAlternativeOrigins(alternativeOrigins, origin, destination);
	}

	public FlightSearchRequest withOrigin(String newOrigin) {
		return new FlightSearchRequest(
				newOrigin,
				destination,
				departureDate,
				returnDate,
				passengers,
				maxBudget,
				cabinClass,
				maxStops,
				List.of());
	}

	static List<String> normalizeAlternativeOrigins(
			List<String> rawAlternatives,
			String origin,
			String destination) {
		if (rawAlternatives == null || rawAlternatives.isEmpty()) {
			return List.of();
		}
		Set<String> normalized = new LinkedHashSet<>();
		for (String candidate : rawAlternatives) {
			String code = normalizeIata(candidate);
			if (code == null || !IATA_PATTERN.matcher(code).matches()) {
				continue;
			}
			if (code.equals(origin) || code.equals(destination)) {
				continue;
			}
			normalized.add(code);
			if (normalized.size() >= MAX_ALTERNATIVE_ORIGINS) {
				break;
			}
		}
		return normalized.isEmpty() ? List.of() : List.copyOf(normalized);
	}

	private static String normalizeIata(String value) {
		return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
	}
}
