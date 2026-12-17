package com.tripmint.alert;

import com.tripmint.search.SearchMode;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.temporal.ChronoUnit;

/**
 * Cross-field validation for {@link SavedSearchRequest}, reusing the V1 rules: {@code FIXED}
 * requires a {@code departureDate}; {@code FLEXIBLE} requires {@code windowStartDate} and
 * {@code windowEndDate} with {@code 1 <= slotCount <= 7}. Origin/destination must differ.
 */
public class SavedSearchRequestValidator
		implements ConstraintValidator<ValidSavedSearchRequest, SavedSearchRequest> {

	static final int MAX_SLOTS = 7;

	@Override
	public boolean isValid(SavedSearchRequest request, ConstraintValidatorContext context) {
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

		if (request.searchMode() == SearchMode.FIXED) {
			if (request.departureDate() == null) {
				addFieldViolation(context, "departureDate", "Departure date is required");
				valid = false;
			} else if (request.returnDate() != null && request.returnDate().isBefore(request.departureDate())) {
				addFieldViolation(context, "returnDate", "Return date must be on or after departure date");
				valid = false;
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
			if (request.windowStartDate() != null && request.windowEndDate() != null) {
				if (request.windowEndDate().isBefore(request.windowStartDate())) {
					addFieldViolation(
							context,
							"windowEndDate",
							"Window end date must be on or after window start date");
					valid = false;
				} else {
					int stayDays = request.stayDurationDays() == null ? 0 : request.stayDurationDays();
					long spanDays = ChronoUnit.DAYS.between(request.windowStartDate(), request.windowEndDate());
					long slotCount = spanDays - stayDays + 1;
					if (slotCount < 1) {
						addFieldViolation(
								context,
								"stayDurationDays",
								"Stay duration exceeds the selected date window (return date must be on or before window end date)");
						valid = false;
					} else if (slotCount > MAX_SLOTS) {
						addFieldViolation(
								context,
								"windowEndDate",
								"Flexible search is limited to "
										+ MAX_SLOTS
										+ " date combinations; please narrow your date window");
						valid = false;
					}
				}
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
