package com.tripmint.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmint.common.CabinClass;
import com.tripmint.pricing.PriceSnapshotService;
import com.tripmint.pricing.SnapshotSource;
import com.tripmint.search.SearchMode;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class AlertEvaluationServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
	private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
	private static final LocalDate TRIP_DATE = LocalDate.of(2026, 12, 20);
	private static final Long USER_ID = 7L;
	private static final Long SEARCH_ID = 1L;

	private SavedSearchRepository savedSearchRepository;
	private PriceAlertRepository priceAlertRepository;
	private PriceSnapshotService priceSnapshotService;
	private AlertNotifier alertNotifier;
	private AlertEvaluationService service;

	@BeforeEach
	void setUp() {
		savedSearchRepository = mock(SavedSearchRepository.class);
		priceAlertRepository = mock(PriceAlertRepository.class);
		priceSnapshotService = mock(PriceSnapshotService.class);
		alertNotifier = mock(AlertNotifier.class);
		service = new AlertEvaluationService(
				savedSearchRepository, priceAlertRepository, priceSnapshotService, alertNotifier, CLOCK);
	}

	@Test
	void recordsSnapshotAndLastCheckedButDoesNotNotifyWithoutTargetPrice() {
		when(savedSearchRepository.findById(SEARCH_ID)).thenReturn(Optional.of(savedSearch(null)));

		service.recordCheckAndNotify(SEARCH_ID, result("90.00"));

		verify(priceSnapshotService).recordSnapshot(
				eq("PAR"), eq("LIS"), eq(TRIP_DATE), eq(null), eq(CabinClass.ECONOMY),
				eq(new BigDecimal("90.00")), eq("EUR"), eq("stub"), eq(SnapshotSource.SCHEDULED));
		verify(alertNotifier, never()).notify(any());
	}

	@Test
	void doesNotNotifyWhenPriceIsAboveTarget() {
		when(savedSearchRepository.findById(SEARCH_ID))
				.thenReturn(Optional.of(savedSearch(new BigDecimal("50.00"))));

		service.recordCheckAndNotify(SEARCH_ID, result("90.00"));

		verify(alertNotifier, never()).notify(any());
	}

	@Test
	void notifiesOnFirstObservationUnderTarget() {
		when(savedSearchRepository.findById(SEARCH_ID))
				.thenReturn(Optional.of(savedSearch(new BigDecimal("100.00"))));
		when(priceAlertRepository.findTopBySavedSearchIdOrderByTriggeredAtDesc(SEARCH_ID))
				.thenReturn(Optional.empty());

		service.recordCheckAndNotify(SEARCH_ID, result("90.00"));

		verify(alertNotifier).notify(any(PriceAlert.class));
	}

	@Test
	void notifiesWhenLastAlertIsOlderThan24Hours() {
		when(savedSearchRepository.findById(SEARCH_ID))
				.thenReturn(Optional.of(savedSearch(new BigDecimal("100.00"))));
		when(priceAlertRepository.findTopBySavedSearchIdOrderByTriggeredAtDesc(SEARCH_ID))
				.thenReturn(Optional.of(alert("95.00", NOW.minusSeconds(25 * 3600))));

		service.recordCheckAndNotify(SEARCH_ID, result("90.00"));

		verify(alertNotifier).notify(any(PriceAlert.class));
	}

	@Test
	void notifiesWhenPriceDropsAtLeastFivePercentWithin24Hours() {
		when(savedSearchRepository.findById(SEARCH_ID))
				.thenReturn(Optional.of(savedSearch(new BigDecimal("100.00"))));
		when(priceAlertRepository.findTopBySavedSearchIdOrderByTriggeredAtDesc(SEARCH_ID))
				.thenReturn(Optional.of(alert("100.00", NOW.minusSeconds(3600))));

		// 90.00 <= 100.00 * 0.95 -> notify (10% drop)
		service.recordCheckAndNotify(SEARCH_ID, result("90.00"));

		verify(alertNotifier).notify(any(PriceAlert.class));
	}

	@Test
	void doesNotNotifyWhenPriceDropsLessThanFivePercentWithin24Hours() {
		when(savedSearchRepository.findById(SEARCH_ID))
				.thenReturn(Optional.of(savedSearch(new BigDecimal("100.00"))));
		when(priceAlertRepository.findTopBySavedSearchIdOrderByTriggeredAtDesc(SEARCH_ID))
				.thenReturn(Optional.of(alert("100.00", NOW.minusSeconds(3600))));

		// 96.00 > 100.00 * 0.95 -> no notify (4% drop)
		service.recordCheckAndNotify(SEARCH_ID, result("96.00"));

		verify(alertNotifier, never()).notify(any());
	}

	@Test
	void doesNotNotifyWhenPriceRisesWithin24Hours() {
		when(savedSearchRepository.findById(SEARCH_ID))
				.thenReturn(Optional.of(savedSearch(new BigDecimal("100.00"))));
		when(priceAlertRepository.findTopBySavedSearchIdOrderByTriggeredAtDesc(SEARCH_ID))
				.thenReturn(Optional.of(alert("90.00", NOW.minusSeconds(3600))));

		service.recordCheckAndNotify(SEARCH_ID, result("95.00"));

		verify(alertNotifier, never()).notify(any());
	}

	@Test
	void createsUnreadAlertWithCorrectMetadata() {
		when(savedSearchRepository.findById(SEARCH_ID))
				.thenReturn(Optional.of(savedSearch(new BigDecimal("100.00"))));
		when(priceAlertRepository.findTopBySavedSearchIdOrderByTriggeredAtDesc(SEARCH_ID))
				.thenReturn(Optional.empty());

		service.recordCheckAndNotify(SEARCH_ID, result("90.00"));

		verify(alertNotifier).notify(argThat(alert ->
				!alert.isRead()
						&& SEARCH_ID.equals(alert.getSavedSearchId())
						&& USER_ID.equals(alert.getUserId())
						&& alert.getObservedPrice().compareTo(new BigDecimal("90.00")) == 0
						&& alert.getTargetPrice().compareTo(new BigDecimal("100.00")) == 0));
	}

	private SavedSearch savedSearch(BigDecimal targetPrice) {
		SavedSearch saved = new SavedSearch(
				USER_ID, "Trip", SearchMode.FIXED, "PAR", "LIS",
				TRIP_DATE, null, null, null, null, 1, CabinClass.ECONOMY, 0, targetPrice, NOW);
		ReflectionTestUtils.setField(saved, "id", SEARCH_ID);
		return saved;
	}

	private PriceAlert alert(String observedPrice, Instant triggeredAt) {
		return new PriceAlert(
				USER_ID, SEARCH_ID, TRIP_DATE, null,
				new BigDecimal("100.00"), new BigDecimal(observedPrice),
				"EUR", "TAP Air Portugal", false, triggeredAt);
	}

	private EvaluationResult result(String observedPrice) {
		return new EvaluationResult(
				new BigDecimal(observedPrice), "EUR", "TAP Air Portugal", "stub", TRIP_DATE, null);
	}
}
