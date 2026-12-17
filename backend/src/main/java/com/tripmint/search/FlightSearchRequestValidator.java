package com.tripmint.search;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.beans.factory.annotation.Autowired;

public class FlightSearchRequestValidator implements ConstraintValidator<ValidFlightSearchRequest, FlightSearchRequest> {

	private static final int MAX_BOOKING_HORIZON_DAYS = 330;

	private final Clock clock;

	public FlightSearchRequestValidator() {
		this(Clock.systemUTC());
	}

	@Autowired
	public FlightSearchRequestValidator(Clock clock) {
		this.clock = clock;
	}

	@Override
	public boolean isValid(FlightSearchRequest request, ConstraintValidatorContext context) {
		if (request == null) {
			return true;
		}

		boolean valid = true;
		context.disableDefaultConstraintViolation();

		if (request.origin() != null
				&& request.destination() != null
				&& request.origin().equalsIgnoreCase(request.destination())) {
			addFieldViolation(context, "destination", "Destination must differ from origin");
			valid = false;
		}

		LocalDate todayUtc = LocalDate.now(clock.withZone(ZoneOffset.UTC));
		if (request.departureDate() != null) {
			if (request.departureDate().isBefore(todayUtc)) {
				addFieldViolation(context, "departureDate", "Departure date must be today or in the future (UTC)");
				valid = false;
			} else if (request.departureDate().isAfter(todayUtc.plusDays(MAX_BOOKING_HORIZON_DAYS))) {
				addFieldViolation(
						context,
						"departureDate",
						"Departure date must be within " + MAX_BOOKING_HORIZON_DAYS + " days");
				valid = false;
			}
		}

		if (request.departureDate() != null
				&& request.returnDate() != null
				&& request.returnDate().isBefore(request.departureDate())) {
			addFieldViolation(context, "returnDate", "Return date must be on or after departure date");
			valid = false;
		}

		return valid;
	}

	private void addFieldViolation(ConstraintValidatorContext context, String field, String message) {
		context.buildConstraintViolationWithTemplate(message)
				.addPropertyNode(field)
				.addConstraintViolation();
	}
}
