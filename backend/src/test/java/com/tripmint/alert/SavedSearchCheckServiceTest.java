package com.tripmint.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmint.common.CabinClass;
import com.tripmint.common.NotFoundException;
import com.tripmint.common.TooManyRequestsException;
import com.tripmint.search.SearchMode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SavedSearchCheckServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");

	@Mock
	private SavedSearchRepository savedSearchRepository;
	@Mock
	private PriceAlertRepository priceAlertRepository;
	@Mock
	private PriceMonitoringScheduler monitoringScheduler;
	@Mock
	private AlertEvaluationService alertEvaluationService;

	@Test
	void enforcesOwnerIsolationAndCooldown() {
		SavedSearch owned = new SavedSearch(
				1L, "Lisbonne", SearchMode.FIXED, "CDG", "LIS",
				LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 6),
				null, null, null, 1, CabinClass.ECONOMY, 1, new BigDecimal("200.00"), NOW.minusSeconds(3600));
		owned.setLastCheckedPrice(new BigDecimal("190.00"));
		owned.setLastCheckedAt(NOW.minusSeconds(20));

		when(savedSearchRepository.findById(10L)).thenReturn(Optional.of(owned));
		SavedSearchCheckService service = new SavedSearchCheckService(
				savedSearchRepository, priceAlertRepository, monitoringScheduler, alertEvaluationService,
				Clock.fixed(NOW, ZoneOffset.UTC));

		assertThatThrownBy(() -> service.checkNow(2L, 10L))
				.isInstanceOf(NotFoundException.class);
		assertThatThrownBy(() -> service.checkNow(1L, 10L))
				.isInstanceOf(TooManyRequestsException.class);
	}

	@Test
	void checksFavoriteAndReportsTriggeredAlert() {
		SavedSearch owned = new SavedSearch(
				1L, "Lisbonne", SearchMode.FIXED, "CDG", "LIS",
				LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 6),
				null, null, null, 1, CabinClass.ECONOMY, 1, new BigDecimal("200.00"), NOW.minusSeconds(3600));
		EvaluationResult eval = new EvaluationResult(
				new BigDecimal("149.00"), "EUR", "TAP", "stub",
				LocalDate.of(2027, 4, 1), LocalDate.of(2027, 4, 6));

		when(savedSearchRepository.findById(10L)).thenReturn(Optional.of(owned));
		when(priceAlertRepository.countBySavedSearchIdAndReadFalse(10L)).thenReturn(0L, 1L);
		when(monitoringScheduler.evaluateSingle(owned)).thenReturn(eval);

		SavedSearchCheckService service = new SavedSearchCheckService(
				savedSearchRepository, priceAlertRepository, monitoringScheduler, alertEvaluationService,
				Clock.fixed(NOW, ZoneOffset.UTC));

		SavedSearchCheckResponse response = service.checkNow(1L, 10L);
		verify(alertEvaluationService).recordCheckAndNotify(10L, eval);
		assertThat(response.alertTriggered()).isTrue();
		assertThat(response.observedPrice()).isEqualByComparingTo("149.00");
	}
}
