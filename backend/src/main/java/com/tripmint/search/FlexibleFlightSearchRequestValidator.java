package com.tripmint.search;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

public class FlexibleFlightSearchRequestValidator
		implements ConstraintValidator<ValidFlexibleFlightSearchRequest, FlexibleFlightSearchRequest> {

	public static final int DEFAULT_MAX_SLOTS = 7;
	private static final int MAX_BOOKING_HORIZON_DAYS = 330;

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

		if (request.origin() != null
				&& request.destination() != null
				&& request.origin().equalsIgnoreCase(request.destination())) {
			addFieldViolation(context, "destination", "Destination must differ from origin");
			valid = false;
		}

		LocalDate todayUtc = LocalDate.now(clock.withZone(ZoneOffset.UTC));
		LocalDate maxDateUtc = todayUtc.plusDays(MAX_BOOKING_HORIZON_DAYS);

		if (request.windowStartDate() != null) {
			if (request.windowStartDate().isBefore(todayUtc)) {
				addFieldViolation(
						context,
						"windowStartDate",
						"Window start date must be today or in the future (UTC)");
				valid = false;
			} else if (request.windowStartDate().isAfter(maxDateUtc)) {
				addFieldViolation(
						context,
						"windowStartDate",
						"Window start date must be within " + MAX_BOOKING_HORIZON_DAYS + " days");
				valid = false;
			}
		}

		if (request.windowEndDate() != null) {
			if (request.windowEndDate().isAfter(maxDateUtc)) {
				addFieldViolation(
						context,
						"windowEndDate",
						"Window end date must be within " + MAX_BOOKING_HORIZON_DAYS + " days");
				valid = false;
			}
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
				if (stayDays >= 0) {
					long spanDays = ChronoUnit.DAYS.between(request.windowStartDate(), request.windowEndDate());
					long slotCount = spanDays - stayDays + 1;
					if (slotCount < 1) {
						addFieldViolation(
								context,
								"stayDurationDays",
								"Stay duration exceeds the selected date window (return date must be on or before window end date)");
						valid = false;
					} else if (slotCount > maxSlots) {
						addFieldViolation(
								context,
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

	private void addFieldViolation(ConstraintValidatorContext context, String field, String message) {
		context.buildConstraintViolationWithTemplate(message)
				.addPropertyNode(field)
				.addConstraintViolation();
	}
}
