package com.tripmint.search;

import java.time.LocalDate;

public record DateSlot(
		LocalDate departureDate,
		LocalDate returnDate) {
}
