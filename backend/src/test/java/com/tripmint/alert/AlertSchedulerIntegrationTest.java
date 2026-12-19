package com.tripmint.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmint.common.CabinClass;
import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.pricing.PriceSnapshot;
import com.tripmint.pricing.PriceSnapshotRepository;
import com.tripmint.pricing.SnapshotSource;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightProvider;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.FlightSegment;
import com.tripmint.search.FlightSlice;
import com.tripmint.search.SearchMode;
import com.tripmint.search.SliceDirection;
import com.tripmint.user.AppUser;
import com.tripmint.user.UserRepository;
import com.tripmint.user.UserRole;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = "tripmint.cache.enabled=false")
class AlertSchedulerIntegrationTest {

	@Autowired
	private PriceMonitoringScheduler scheduler;

	@Autowired
	private SavedSearchRepository savedSearchRepository;

	@Autowired
	private PriceAlertRepository priceAlertRepository;

	@Autowired
	private PriceSnapshotRepository priceSnapshotRepository;

	@Autowired
	private UserRepository userRepository;

	@MockitoBean
	private FlightProvider flightProvider;

	@BeforeEach
	void cleanUp() {
		priceAlertRepository.deleteAll();
		savedSearchRepository.deleteAll();
		priceSnapshotRepository.deleteAll();
		userRepository.deleteAll();
		when(flightProvider.providerName()).thenReturn("mock");
	}

	@Test
	void recordsScheduledSnapshotAndCreatesAlertEndToEnd() {
		when(flightProvider.searchFlights(any())).thenReturn(List.of(offer("89.50")));
		AppUser user = userRepository.save(new AppUser(
				"alice@tripmint.dev", "hash", "Alice", UserRole.USER, Instant.now()));
		SavedSearch saved = savedSearchRepository.save(fixedSearch(user.getId(), new BigDecimal("100.00")));

		scheduler.monitorPrices();

		List<PriceSnapshot> snapshots = priceSnapshotRepository.findAll();
		assertThat(snapshots).hasSize(1);
		assertThat(snapshots.getFirst().getSource()).isEqualTo(SnapshotSource.SCHEDULED);
		assertThat(snapshots.getFirst().getPrice()).isEqualByComparingTo("89.50");
		assertThat(snapshots.getFirst().getProvider()).isEqualTo("mock");

		SavedSearch reloaded = savedSearchRepository.findById(saved.getId()).orElseThrow();
		assertThat(reloaded.getLastCheckedPrice()).isEqualByComparingTo("89.50");
		assertThat(reloaded.getLastCheckedAt()).isNotNull();

		List<PriceAlert> alerts = priceAlertRepository.findAll();
		assertThat(alerts).hasSize(1);
		assertThat(alerts.getFirst().getObservedPrice()).isEqualByComparingTo("89.50");
		assertThat(alerts.getFirst().isRead()).isFalse();
	}

	@Test
	void antiSpamPreventsDuplicateAlertWithin24HoursWithoutFivePercentDrop() {
		when(flightProvider.searchFlights(any())).thenReturn(List.of(offer("96.00")));
		AppUser user = userRepository.save(new AppUser(
				"alice@tripmint.dev", "hash", "Alice", UserRole.USER, Instant.now()));
		SavedSearch saved = savedSearchRepository.save(fixedSearch(user.getId(), new BigDecimal("100.00")));
		// recent alert (1h ago) observed at 100.00 -> 96.00 is only a 4% drop
		priceAlertRepository.save(new PriceAlert(
				user.getId(), saved.getId(), saved.getDepartureDate(), saved.getReturnDate(),
				new BigDecimal("100.00"), new BigDecimal("100.00"), "EUR", "mock", false,
				Instant.now().minusSeconds(3600)));

		scheduler.monitorPrices();

		assertThat(priceSnapshotRepository.findAll()).hasSize(1);
		assertThat(priceAlertRepository.findAll()).hasSize(1);
	}

	@Test
	void partialProviderFailureIsSkippedWithoutInterruptingOthers() {
		when(flightProvider.searchFlights(any())).thenAnswer(invocation -> {
			FlightSearchRequest request = invocation.getArgument(0);
			if ("STN".equals(request.origin())) {
				throw new ProviderTimeoutException("Simulated timeout");
			}
			return List.of(offer("89.50"));
		});
		AppUser user = userRepository.save(new AppUser(
				"alice@tripmint.dev", "hash", "Alice", UserRole.USER, Instant.now()));
		SavedSearch ok = savedSearchRepository.save(fixedSearch(user.getId(), new BigDecimal("100.00")));
		SavedSearch failing = savedSearchRepository.save(new SavedSearch(
				user.getId(), "Failing", SearchMode.FIXED, "STN", "LHR",
				LocalDate.now(ZoneOffset.UTC).plusDays(20), null,
				null, null, null, 1, CabinClass.ECONOMY, 0, new BigDecimal("100.00"), Instant.now()));

		scheduler.monitorPrices();

		assertThat(priceSnapshotRepository.findAll()).hasSize(1);
		assertThat(priceAlertRepository.findAll()).hasSize(1);
		assertThat(priceAlertRepository.findAll().getFirst().getSavedSearchId()).isEqualTo(ok.getId());
		assertThat(savedSearchRepository.findById(failing.getId()).orElseThrow().getLastCheckedAt()).isNull();
	}

	@Test
	void deactivatesExpiredSearchWithoutRecordingSnapshot() {
		AppUser user = userRepository.save(new AppUser(
				"alice@tripmint.dev", "hash", "Alice", UserRole.USER, Instant.now()));
		SavedSearch expired = savedSearchRepository.save(new SavedSearch(
				user.getId(), "Expired", SearchMode.FIXED, "PAR", "LIS",
				LocalDate.now(ZoneOffset.UTC).minusDays(1), null,
				null, null, null, 1, CabinClass.ECONOMY, 0, new BigDecimal("100.00"), Instant.now()));

		scheduler.monitorPrices();

		assertThat(savedSearchRepository.findById(expired.getId()).orElseThrow().isActive()).isFalse();
		assertThat(priceSnapshotRepository.findAll()).isEmpty();
		verify(flightProvider, never()).searchFlights(any());
	}

	private static SavedSearch fixedSearch(Long userId, BigDecimal targetPrice) {
		return new SavedSearch(
				userId, "Trip", SearchMode.FIXED, "PAR", "LIS",
				LocalDate.now(ZoneOffset.UTC).plusDays(20), null,
				null, null, null, 1, CabinClass.ECONOMY, 0, targetPrice, Instant.now());
	}

	private static FlightOffer offer(String amount) {
		LocalDate date = LocalDate.now(ZoneOffset.UTC).plusDays(20);
		LocalDateTime dep = LocalDateTime.of(date, java.time.LocalTime.of(8, 0));
		LocalDateTime arr = dep.plusMinutes(120);
		FlightSegment segment = new FlightSegment(
				"CDG", "LIS", dep, arr, 120, "TP", "TAP Air Portugal", "TAP Air Portugal", "TP123");
		FlightSlice slice = new FlightSlice(
				SliceDirection.OUTBOUND, "CDG", "LIS", dep, arr, 120, 0, List.of(segment));
		return new FlightOffer(
				"off_1", "mock", new BigDecimal(amount), "EUR", "TP", "TAP Air Portugal",
				Instant.now().plusSeconds(1800), List.of(slice));
	}
}
