package com.tripmint.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.tripmint.common.CabinClass;
import com.tripmint.search.SearchMode;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "tripmint.flexible-search.max-slots=3")
class SavedSearchRequestValidatorConfigurationTest {

	@Autowired
	private Validator validator;

	@Test
	void enforcesMaxSlotsReadFromConfigurationProperty() {
		LocalDate start = LocalDate.now(ZoneOffset.UTC).plusDays(30);
		// span 4 days, stay 1 day -> 4 slots: valid under default 7, rejected with max-slots=3
		SavedSearchRequest request = new SavedSearchRequest(
				"Trip", SearchMode.FLEXIBLE, "PAR", "LIS",
				null, null, start, start.plusDays(4), 1,
				1, CabinClass.ECONOMY, 0, new BigDecimal("160.00"));

		Set<ConstraintViolation<SavedSearchRequest>> violations = validator.validate(request);

		assertThat(violations)
				.extracting(violation -> violation.getPropertyPath().toString(),
						ConstraintViolation::getMessage)
				.containsExactly(tuple(
						"windowEndDate",
						"Flexible search is limited to 3 date combinations; please narrow your date window"));
	}
}
