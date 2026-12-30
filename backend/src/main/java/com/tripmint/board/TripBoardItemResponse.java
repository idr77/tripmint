package com.tripmint.board;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record TripBoardItemResponse(
		Long id,
		String label,
		String mode,
		String origin,
		String destination,
		LocalDate departureDate,
		LocalDate returnDate,
		String carrierName,
		BigDecimal totalPrice,
		String currency,
		int durationMinutes,
		int stops,
		BigDecimal co2Kg,
		String bookingUrl,
		Instant createdAt) {

	public static TripBoardItemResponse from(TripBoardItem item) {
		return new TripBoardItemResponse(
				item.getId(),
				item.getLabel(),
				item.getMode(),
				item.getOrigin(),
				item.getDestination(),
				item.getDepartureDate(),
				item.getReturnDate(),
				item.getCarrierName(),
				item.getTotalPrice(),
				item.getCurrency(),
				item.getDurationMinutes(),
				item.getStops(),
				item.getCo2Kg(),
				item.getBookingUrl(),
				item.getCreatedAt());
	}
}
