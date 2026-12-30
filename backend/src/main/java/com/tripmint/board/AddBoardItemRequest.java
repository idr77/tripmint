package com.tripmint.board;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

public record AddBoardItemRequest(
		@NotBlank(message = "Label is required")
		@Size(max = 160, message = "Label must be at most 160 characters")
		String label,

		@NotBlank(message = "Transport mode is required")
		@Size(max = 16, message = "Mode must be at most 16 characters")
		String mode,

		@NotBlank(message = "Origin IATA code is required")
		@Pattern(regexp = "^[A-Z]{3}$", message = "Origin must be a 3-letter IATA code")
		String origin,

		@NotBlank(message = "Destination IATA code is required")
		@Pattern(regexp = "^[A-Z]{3}$", message = "Destination must be a 3-letter IATA code")
		String destination,

		@NotNull(message = "Departure date is required")
		LocalDate departureDate,

		LocalDate returnDate,

		@NotBlank(message = "Carrier name is required")
		@Size(max = 120, message = "Carrier name must be at most 120 characters")
		String carrierName,

		@NotNull(message = "Total price is required")
		@DecimalMin(value = "0.00", message = "Total price must be non-negative")
		BigDecimal totalPrice,

		@Size(min = 3, max = 3, message = "Currency must be a 3-letter code")
		String currency,

		@NotNull(message = "Duration is required")
		@Min(value = 0, message = "Duration must be non-negative")
		Integer durationMinutes,

		@Min(value = 0, message = "Stops must be non-negative")
		Integer stops,

		@DecimalMin(value = "0.0", message = "CO2 must be non-negative")
		BigDecimal co2Kg,

		@Size(max = 512, message = "Booking URL must be at most 512 characters")
		String bookingUrl) {

	public AddBoardItemRequest {
		label = trimToNull(label);
		mode = normalizeUpper(mode);
		origin = normalizeUpper(origin);
		destination = normalizeUpper(destination);
		carrierName = trimToNull(carrierName);
		currency = (currency == null || currency.isBlank()) ? "EUR" : normalizeUpper(currency);
		stops = stops == null ? 0 : stops;
		bookingUrl = trimToNull(bookingUrl);
	}

	private static String normalizeUpper(String value) {
		return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
	}

	private static String trimToNull(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}
}
