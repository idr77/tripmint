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
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SavedSearchRequestValidatorTest {

	private static final LocalDate TODAY = LocalDate.now(ZoneOffset.UTC);

	private static Validator validator;

	@BeforeAll
	static void setUpValidator() {
		try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
			validator = factory.getValidator();
		}
	}

	@Test
	void acceptsValidFixedSearch() {
		SavedSearchRequest request = fixedRequest(TODAY.plusDays(30));
		assertThat(validate(request)).isEmpty();
	}

	@Test
	void acceptsFixedSearchAt330DaysHorizon() {
		SavedSearchRequest request = fixedRequest(TODAY.plusDays(330));
		assertThat(validate(request)).isEmpty();
	}

	@Test
	void acceptsValidFlexibleSearch() {
		SavedSearchRequest request = flexibleRequest(
				TODAY.plusDays(30), TODAY.plusDays(40), 5);
		assertThat(validate(request)).isEmpty();
	}

	@Test
	void rejectsFixedSearchWithoutDepartureDate() {
		SavedSearchRequest request = fixedRequest(null);
		assertThat(fieldErrors(request)).containsKey("departureDate");
	}

	@Test
	void rejectsFixedSearchWithPastDepartureDate() {
		SavedSearchRequest request = fixedRequest(TODAY.minusDays(1));
		assertThat(fieldErrors(request))
				.containsEntry("departureDate", "Departure date must be today or in the future (UTC)");
	}

	@Test
	void rejectsFixedSearchBeyond330DaysHorizon() {
		SavedSearchRequest request = fixedRequest(TODAY.plusDays(331));
		assertThat(fieldErrors(request))
				.containsEntry("departureDate", "Departure date must be within 330 days");
	}

	@Test
	void rejectsFixedSearchWithReturnDateBeforeDeparture() {
		SavedSearchRequest request = fixedRequest(
				TODAY.plusDays(30), TODAY.plusDays(25));
		assertThat(fieldErrors(request)).containsKey("returnDate");
	}

	@Test
	void rejectsFlexibleSearchWithoutWindowDates() {
		SavedSearchRequest request = flexibleRequest(null, null, 5);
		assertThat(fieldErrors(request)).containsKeys("windowStartDate", "windowEndDate");
	}

	@Test
	void rejectsFlexibleSearchWithPastWindowStart() {
		SavedSearchRequest request = flexibleRequest(
				TODAY.minusDays(1), TODAY.plusDays(5), 2);
		assertThat(fieldErrors(request))
				.containsEntry("windowStartDate", "Window start date must be today or in the future (UTC)");
	}

	@Test
	void rejectsFlexibleSearchWindowEndBeyond330DaysHorizon() {
		// span 6 days, stay 5 days -> 2 slots <= 7, only the horizon rule is violated
		SavedSearchRequest request = flexibleRequest(
				TODAY.plusDays(325), TODAY.plusDays(331), 5);
		assertThat(fieldErrors(request))
				.containsEntry("windowEndDate", "Window end date must be within 330 days");
	}

	@Test
	void rejectsFlexibleSearchWindowStartBeyond330DaysHorizon() {
		SavedSearchRequest request = flexibleRequest(
				TODAY.plusDays(331), TODAY.plusDays(331), 1);
		assertThat(fieldErrors(request))
				.containsEntry("windowStartDate", "Window start date must be within 330 days");
	}

	@Test
	void rejectsFlexibleSearchWhenWindowExceedsSevenCombinations() {
		// span 10 days, stay 1 day -> 10 slots > 7
		SavedSearchRequest request = flexibleRequest(
				TODAY.plusDays(30), TODAY.plusDays(40), 1);
		assertThat(fieldErrors(request)).containsKey("windowEndDate");
	}

	@Test
	void rejectsFlexibleSearchWhenStayDurationExceedsWindow() {
		// span 3 days, stay 5 days -> slot count < 1
		SavedSearchRequest request = flexibleRequest(
				TODAY.plusDays(30), TODAY.plusDays(33), 5);
		assertThat(fieldErrors(request)).containsKey("stayDurationDays");
	}

	@Test
	void rejectsWhenOriginEqualsDestination() {
		SavedSearchRequest request = new SavedSearchRequest(
				"Trip", SearchMode.FIXED, "PAR", "PAR",
				TODAY.plusDays(30), null, null, null, null,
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
