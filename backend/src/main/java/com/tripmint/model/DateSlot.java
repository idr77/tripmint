package com.tripmint.model;

import java.time.LocalDate;

public record DateSlot(
		LocalDate departureDate,
		LocalDate returnDate) {
}
