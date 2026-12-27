package com.tripmint.search;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.function.BiConsumer;

/**
 * Shared date/criteria validation rules for flight searches (V1 fixed/flexible searches and V2
 * saved searches) so every entry point enforces the same booking horizon, future-date and
 * flexible-window constraints.
 */
public final class FlightSearchValidationRules {

	public static final int DEFAULT_MAX_SLOTS = 7;
	public static final int MAX_BOOKING_HORIZON_DAYS = 330;

	private FlightSearchValidationRules() {
	}

	public static LocalDate todayUtc(Clock clock) {
		return LocalDate.now(clock.withZone(ZoneOffset.UTC));
	}

	public static boolean validateOriginDestination(
			String origin,
			String destination,
			BiConsumer<String, String> violation) {
		if (origin != null && destination != null && origin.equalsIgnoreCase(destination)) {
			violation.accept("destination", "Destination must differ from origin");
			return false;
		}
		return true;
	}

	public static boolean validateDepartureDate(
			LocalDate departureDate,
			LocalDate todayUtc,
			BiConsumer<String, String> violation) {
		if (departureDate == null) {
			return true;
		}
		if (departureDate.isBefore(todayUtc)) {
			violation.accept("departureDate", "Departure date must be today or in the future (UTC)");
			return false;
		}
		if (departureDate.isAfter(todayUtc.plusDays(MAX_BOOKING_HORIZON_DAYS))) {
			violation.accept(
					"departureDate",
					"Departure date must be within " + MAX_BOOKING_HORIZON_DAYS + " days");
			return false;
		}
		return true;
	}

	public static boolean validateReturnDate(
			LocalDate departureDate,
			LocalDate returnDate,
			BiConsumer<String, String> violation) {
		if (departureDate != null && returnDate != null && returnDate.isBefore(departureDate)) {
			violation.accept("returnDate", "Return date must be on or after departure date");
			return false;
		}
		return true;
	}

	public static boolean validateFlexibleWindow(
			LocalDate windowStartDate,
			LocalDate windowEndDate,
			Integer stayDurationDays,
			LocalDate todayUtc,
			int maxSlots,
			BiConsumer<String, String> violation) {
		boolean valid = true;
		LocalDate maxDateUtc = todayUtc.plusDays(MAX_BOOKING_HORIZON_DAYS);

		if (windowStartDate != null) {
			if (windowStartDate.isBefore(todayUtc)) {
				violation.accept(
						"windowStartDate",
						"Window start date must be today or in the future (UTC)");
				valid = false;
			} else if (windowStartDate.isAfter(maxDateUtc)) {
				violation.accept(
						"windowStartDate",
						"Window start date must be within " + MAX_BOOKING_HORIZON_DAYS + " days");
				valid = false;
			}
		}

		if (windowEndDate != null && windowEndDate.isAfter(maxDateUtc)) {
			violation.accept(
					"windowEndDate",
					"Window end date must be within " + MAX_BOOKING_HORIZON_DAYS + " days");
			valid = false;
		}

		if (windowStartDate != null && windowEndDate != null) {
			if (windowEndDate.isBefore(windowStartDate)) {
				violation.accept(
						"windowEndDate",
						"Window end date must be on or after window start date");
				valid = false;
			} else {
				int stayDays = stayDurationDays == null ? 0 : stayDurationDays;
				if (stayDays >= 0) {
					long spanDays = ChronoUnit.DAYS.between(windowStartDate, windowEndDate);
					long slotCount = spanDays - stayDays + 1;
					if (slotCount < 1) {
						violation.accept(
								"stayDurationDays",
								"Stay duration exceeds the selected date window (return date must be on or before window end date)");
						valid = false;
					} else if (slotCount > maxSlots) {
						violation.accept(
								"windowEndDate",
								"Flexible search is limited to "
										+ maxSlots
										+ " date combinations; please narrow your date window");
						valid = false;
					}
				}
			}
		}

		return valid;
	}
}
