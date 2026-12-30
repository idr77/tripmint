package com.tripmint.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.tripmint.common.CabinClass;
import com.tripmint.pricing.PriceSnapshotRepository;
import com.tripmint.search.SearchMode;
import com.tripmint.user.AppUser;
import com.tripmint.user.UserRepository;
import com.tripmint.user.UserRole;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = {
		"tripmint.alert.scheduler.enabled=false",
		"tripmint.alert.webhook.enabled=true",
		"tripmint.alert.webhook.url=https://hooks.example.test/alerts",
		"tripmint.jwt.secret=dHJpcG1pbnQtdGVzdC1qd3Qtc2VjcmV0LWtleS0xMjM0NTY3OA=="
})
@ActiveProfiles("test")
class WebhookAlertAfterCommitIntegrationTest {

	@Autowired
	private AlertEvaluationService alertEvaluationService;

	@Autowired
	private InAppAlertNotifier inAppAlertNotifier;

	@Autowired
	private SavedSearchRepository savedSearchRepository;

	@Autowired
	private PriceAlertRepository priceAlertRepository;

	@Autowired
	private PriceSnapshotRepository priceSnapshotRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private TransactionTemplate transactionTemplate;

	@MockitoSpyBean
	private WebhookAlertNotifier webhookAlertNotifier;

	@BeforeEach
	void setUp() {
		priceAlertRepository.deleteAll();
		savedSearchRepository.deleteAll();
		priceSnapshotRepository.deleteAll();
		userRepository.deleteAll();
		doNothing().when(webhookAlertNotifier).notify(any(PriceAlert.class));
	}

	@Test
	void dispatchesWebhookAfterEvaluationCommits() {
		AppUser user = userRepository.save(new AppUser(
				"webhook-commit@tripmint.dev", "hash", "Alice", UserRole.USER, Instant.now()));
		SavedSearch saved = savedSearchRepository.save(fixedSearch(user.getId(), new BigDecimal("100.00")));
		LocalDate departureDate = saved.getDepartureDate();

		alertEvaluationService.recordCheckAndNotify(
				saved.getId(),
				new EvaluationResult(
						new BigDecimal("89.50"),
						"EUR",
						"TAP Air Portugal",
						"stub",
						departureDate,
						null));

		assertThat(priceAlertRepository.findAll()).hasSize(1);
		verify(webhookAlertNotifier).notify(any(PriceAlert.class));
	}

	@Test
	void doesNotDispatchWebhookWhenTransactionRollsBack() {
		AppUser user = userRepository.save(new AppUser(
				"webhook-rollback@tripmint.dev", "hash", "Bob", UserRole.USER, Instant.now()));
		SavedSearch saved = savedSearchRepository.save(fixedSearch(user.getId(), new BigDecimal("100.00")));
		PriceAlert alert = new PriceAlert(
				user.getId(),
				saved.getId(),
				saved.getDepartureDate(),
				null,
				new BigDecimal("100.00"),
				new BigDecimal("89.50"),
				"EUR",
				"TAP Air Portugal",
				false,
				Instant.now());

		transactionTemplate.executeWithoutResult(status -> {
			inAppAlertNotifier.notify(alert);
			status.setRollbackOnly();
		});

		assertThat(priceAlertRepository.findAll()).isEmpty();
		verify(webhookAlertNotifier, never()).notify(any(PriceAlert.class));
	}

	private static SavedSearch fixedSearch(Long userId, BigDecimal targetPrice) {
		return new SavedSearch(
				userId,
				"Trip",
				SearchMode.FIXED,
				"PAR",
				"LIS",
				LocalDate.now(ZoneOffset.UTC).plusDays(20),
				null,
				null,
				null,
				null,
				1,
				CabinClass.ECONOMY,
				0,
				targetPrice,
				Instant.now());
	}
}
