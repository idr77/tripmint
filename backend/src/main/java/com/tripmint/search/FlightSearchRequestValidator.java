package com.tripmint.search;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.Clock;
import java.time.LocalDate;
import java.util.function.BiConsumer;
import org.springframework.beans.factory.annotation.Autowired;

public class FlightSearchRequestValidator implements ConstraintValidator<ValidFlightSearchRequest, FlightSearchRequest> {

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
		BiConsumer<String, String> violation = (field, message) -> addFieldViolation(context, field, message);

		if (!FlightSearchValidationRules.validateOriginDestination(
				request.origin(), request.destination(), violation)) {
			valid = false;
		}

		LocalDate todayUtc = FlightSearchValidationRules.todayUtc(clock);
		if (!FlightSearchValidationRules.validateDepartureDate(
				request.departureDate(), todayUtc, violation)) {
			valid = false;
		}
		if (!FlightSearchValidationRules.validateReturnDate(
				request.departureDate(), request.returnDate(), violation)) {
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
