package com.tripmint.alert;

import static org.assertj.core.api.Assertions.assertThat;

import com.tripmint.common.CabinClass;
import com.tripmint.search.SearchMode;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SavedSearchRequestValidatorTest {

	private static Validator validator;

	@BeforeAll
	static void setUpValidator() {
		try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
			validator = factory.getValidator();
		}
	}

	@Test
	void acceptsValidFixedSearch() {
		SavedSearchRequest request = fixedRequest(LocalDate.of(2027, 3, 10));
		assertThat(validate(request)).isEmpty();
	}

	@Test
	void acceptsValidFlexibleSearch() {
		SavedSearchRequest request = flexibleRequest(
				LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 20), 5);
		assertThat(validate(request)).isEmpty();
	}

	@Test
	void rejectsFixedSearchWithoutDepartureDate() {
		SavedSearchRequest request = fixedRequest(null);
		assertThat(fieldErrors(request)).containsKey("departureDate");
	}

	@Test
	void rejectsFixedSearchWithReturnDateBeforeDeparture() {
		SavedSearchRequest request = fixedRequest(
				LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 5));
		assertThat(fieldErrors(request)).containsKey("returnDate");
	}

	@Test
	void rejectsFlexibleSearchWithoutWindowDates() {
		SavedSearchRequest request = flexibleRequest(null, null, 5);
		assertThat(fieldErrors(request)).containsKeys("windowStartDate", "windowEndDate");
	}

	@Test
	void rejectsFlexibleSearchWhenWindowExceedsSevenCombinations() {
		// span 10 days, stay 1 day -> 10 slots > 7
		SavedSearchRequest request = flexibleRequest(
				LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 20), 1);
		assertThat(fieldErrors(request)).containsKey("windowEndDate");
	}

	@Test
	void rejectsFlexibleSearchWhenStayDurationExceedsWindow() {
		// span 3 days, stay 5 days -> slot count < 1
		SavedSearchRequest request = flexibleRequest(
				LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 13), 5);
		assertThat(fieldErrors(request)).containsKey("stayDurationDays");
	}

	@Test
	void rejectsWhenOriginEqualsDestination() {
		SavedSearchRequest request = new SavedSearchRequest(
				"Trip", SearchMode.FIXED, "PAR", "PAR",
				LocalDate.of(2027, 3, 10), null, null, null, null,
				1, CabinClass.ECONOMY, 0, null);
		assertThat(fieldErrors(request)).containsKey("destination");
	}

	private static Set<ConstraintViolation<SavedSearchRequest>> validate(SavedSearchRequest request) {
		return validator.validate(request);
	}

	private static Map<String, String> fieldErrors(SavedSearchRequest request) {
		return validate(request).stream()
				.collect(Collectors.toMap(
						violation -> violation.getPropertyPath().toString(),
						ConstraintViolation::getMessage,
						(first, second) -> first));
	}

	private static SavedSearchRequest fixedRequest(LocalDate departureDate) {
		return fixedRequest(departureDate, null);
	}

	private static SavedSearchRequest fixedRequest(LocalDate departureDate, LocalDate returnDate) {
		return new SavedSearchRequest(
				"Trip", SearchMode.FIXED, "PAR", "LIS",
				departureDate, returnDate, null, null, null,
				1, CabinClass.ECONOMY, 0, new BigDecimal("160.00"));
	}

	private static SavedSearchRequest flexibleRequest(
			LocalDate windowStartDate, LocalDate windowEndDate, Integer stayDurationDays) {
		return new SavedSearchRequest(
				"Trip", SearchMode.FLEXIBLE, "PAR", "LIS",
				null, null, windowStartDate, windowEndDate, stayDurationDays,
				1, CabinClass.ECONOMY, 0, new BigDecimal("160.00"));
	}
}
