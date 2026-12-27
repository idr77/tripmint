package com.tripmint.alert;

import com.tripmint.search.FlightSearchValidationRules;
import com.tripmint.search.SearchMode;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.Clock;
import java.time.LocalDate;
import java.util.function.BiConsumer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/**
 * Cross-field validation for {@link SavedSearchRequest}, aligned with the V1 flight search rules:
 * dates must be today or later in UTC and within the 330-day booking horizon; {@code FIXED}
 * requires a {@code departureDate}; {@code FLEXIBLE} requires {@code windowStartDate} and
 * {@code windowEndDate} with a coherent stay duration and {@code 1 <= slotCount <= maxSlots}
 * (configured via {@code tripmint.flexible-search.max-slots}, default 7). Origin/destination
 * must differ.
 */
public class SavedSearchRequestValidator
		implements ConstraintValidator<ValidSavedSearchRequest, SavedSearchRequest> {

	private final Clock clock;
	private final int maxSlots;

	public SavedSearchRequestValidator() {
		this(Clock.systemUTC(), FlightSearchValidationRules.DEFAULT_MAX_SLOTS);
	}

	@Autowired
	public SavedSearchRequestValidator(
			Clock clock,
			@Value("${tripmint.flexible-search.max-slots:7}") int maxSlots) {
		this.clock = clock;
		this.maxSlots = maxSlots > 0 ? maxSlots : FlightSearchValidationRules.DEFAULT_MAX_SLOTS;
	}

	@Override
	public boolean isValid(SavedSearchRequest request, ConstraintValidatorContext context) {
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

		if (request.searchMode() == SearchMode.FIXED) {
			if (request.departureDate() == null) {
				addFieldViolation(context, "departureDate", "Departure date is required");
				valid = false;
			} else {
				if (!FlightSearchValidationRules.validateDepartureDate(
						request.departureDate(), todayUtc, violation)) {
					valid = false;
				}
				if (!FlightSearchValidationRules.validateReturnDate(
						request.departureDate(), request.returnDate(), violation)) {
					valid = false;
				}
			}
		} else if (request.searchMode() == SearchMode.FLEXIBLE) {
			if (request.windowStartDate() == null) {
				addFieldViolation(context, "windowStartDate", "Window start date is required");
				valid = false;
			}
			if (request.windowEndDate() == null) {
				addFieldViolation(context, "windowEndDate", "Window end date is required");
				valid = false;
			}
			if (!FlightSearchValidationRules.validateFlexibleWindow(
					request.windowStartDate(),
					request.windowEndDate(),
					request.stayDurationDays(),
					todayUtc,
					maxSlots,
					violation)) {
				valid = false;
			}
		}

		return valid;
	}

	private void addFieldViolation(ConstraintValidatorContext context, String field, String message) {
		context.buildConstraintViolationWithTemplate(message)
				.addPropertyNode(field)
				.addConstraintViolation();
	}
}
