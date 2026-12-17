package com.tripmint.search;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.Clock;
import java.time.LocalDate;
import java.util.function.BiConsumer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

public class FlexibleFlightSearchRequestValidator
		implements ConstraintValidator<ValidFlexibleFlightSearchRequest, FlexibleFlightSearchRequest> {

	public static final int DEFAULT_MAX_SLOTS = FlightSearchValidationRules.DEFAULT_MAX_SLOTS;

	private final Clock clock;
	private final int maxSlots;

	public FlexibleFlightSearchRequestValidator() {
		this(Clock.systemUTC(), DEFAULT_MAX_SLOTS);
	}

	@Autowired
	public FlexibleFlightSearchRequestValidator(
			Clock clock,
			@Value("${tripmint.flexible-search.max-slots:7}") int maxSlots) {
		this.clock = clock;
		this.maxSlots = maxSlots > 0 ? maxSlots : DEFAULT_MAX_SLOTS;
	}

	@Override
	public boolean isValid(FlexibleFlightSearchRequest request, ConstraintValidatorContext context) {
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
		if (!FlightSearchValidationRules.validateFlexibleWindow(
				request.windowStartDate(),
				request.windowEndDate(),
				request.stayDurationDays(),
				todayUtc,
				maxSlots,
				violation)) {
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
