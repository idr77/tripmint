package com.tripmint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmint.alert.AlertEvaluationService;
import com.tripmint.alert.AlertNotifier;
import com.tripmint.alert.EvaluationResult;
import com.tripmint.alert.PriceAlert;
import com.tripmint.alert.PriceAlertRepository;
import com.tripmint.alert.SavedSearch;
import com.tripmint.alert.SavedSearchRepository;
import com.tripmint.common.CabinClass;
import com.tripmint.pricing.PriceSnapshot;
import com.tripmint.pricing.PriceSnapshotRepository;
import com.tripmint.pricing.PriceSnapshotService;
import com.tripmint.pricing.PriceTrendResponse;
import com.tripmint.pricing.PriceVerdict;
import com.tripmint.pricing.SnapshotSource;
import com.tripmint.search.SearchMode;
import com.tripmint.user.UserRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Critical SQL integration tests executed against a real PostgreSQL 18 container (US-T13).
 *
 * <p>{@code disabledWithoutDocker = true} keeps local {@code ./mvnw test} green on machines
 * where the Docker daemon is not running: the whole class is reported as skipped. On CI
 * ({@code ubuntu-latest}, Docker available) the container starts and every test executes.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
		"spring.jpa.hibernate.ddl-auto=validate",
		"spring.flyway.enabled=true",
		"tripmint.alert.scheduler.enabled=false",
		"tripmint.jwt.secret=dHJpcG1pbnQtdGVzdC1qd3Qtc2VjcmV0LWtleS0xMjM0NTY3OA=="
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class Postgres18IntegrationTest {

	private static final String FIXED_PAYLOAD = """
			{
			  "label": "Lisbonne printemps",
			  "searchMode": "FIXED",
			  "origin": "PAR",
			  "destination": "LIS",
			  "departureDate": "2027-03-10",
			  "returnDate": "2027-03-15",
			  "passengers": 1,
			  "cabinClass": "ECONOMY",
			  "maxStops": 1,
			  "targetPrice": 160.00
			}
			""";

	@Container
	@ServiceConnection
	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PriceSnapshotRepository priceSnapshotRepository;

	@Autowired
	private PriceSnapshotService priceSnapshotService;

	@Autowired
	private SavedSearchRepository savedSearchRepository;

	@Autowired
	private PriceAlertRepository priceAlertRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private AlertEvaluationService alertEvaluationService;

	@Value("${spring.jpa.hibernate.ddl-auto}")
	private String ddlAuto;

	@MockitoBean
	private AlertNotifier alertNotifier;

	@BeforeEach
	void cleanUp() {
		reset(alertNotifier);
		priceAlertRepository.deleteAll();
		savedSearchRepository.deleteAll();
		userRepository.deleteAll();
		priceSnapshotRepository.deleteAll();
	}

	@Test
	void runsFlywayV1ToV5AndValidatesHibernateSchemaOnRealPostgres18() {
		assertThat(POSTGRES.getDockerImageName()).isEqualTo("postgres:18-alpine");
		assertThat(ddlAuto).isEqualTo("validate");

		Integer serverMajorVersion = jdbcTemplate.queryForObject(
				"SELECT current_setting('server_version_num')::int / 10000", Integer.class);
		assertThat(serverMajorVersion).isEqualTo(18);

		List<String> appliedVersions = jdbcTemplate.queryForList(
				"SELECT version FROM flyway_schema_history WHERE success = true ORDER BY installed_rank",
				String.class);
		assertThat(appliedVersions).containsExactly("1", "2", "3", "4", "5", "6", "7");

		List<String> tables = jdbcTemplate.queryForList(
				"SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'",
				String.class);
		assertThat(tables).contains(
				"search_logs", "price_snapshots", "users", "saved_searches", "price_alerts",
				"trip_boards", "trip_board_items");

		List<String> indexes = jdbcTemplate.queryForList(
				"SELECT indexname FROM pg_indexes WHERE schemaname = 'public'",
				String.class);
		assertThat(indexes).contains(
				"idx_search_logs_created_at",
				"idx_search_logs_user_created",
				"idx_price_snapshots_route_date",
				"idx_saved_searches_user_active",
				"idx_price_alerts_user_unread",
				"idx_trip_boards_user_created",
				"idx_trip_board_items_board");

		List<String> foreignKeys = jdbcTemplate.queryForList(
				"SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE contype = 'f'",
				String.class);
		assertThat(foreignKeys)
				.anyMatch(def -> def.contains("FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE"))
				.anyMatch(def -> def.contains("FOREIGN KEY (saved_search_id) REFERENCES saved_searches(id) ON DELETE CASCADE"));

		List<String> uniqueConstraints = jdbcTemplate.queryForList(
				"SELECT pg_get_constraintdef(oid) FROM pg_constraint WHERE conrelid = 'users'::regclass AND contype = 'u'",
				String.class);
		assertThat(uniqueConstraints).anyMatch(def -> def.contains("UNIQUE (email)"));
	}

	@Test
	void computesWindowFunctionsOnPostgres18AndKeepsVerdictConsistent() {
		LocalDate today = LocalDate.now(ZoneOffset.UTC);
		LocalDate tripDate = today.plusDays(20);

		// Outside the 30-day window: must be excluded by recorded_at >= :since.
		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "500.00", tripDate, 45, 12);
		// Other route and other cabin: must not pollute PAR -> LIS ECONOMY stats.
		saveSnapshot("PAR", "MAD", CabinClass.ECONOMY, "10.00", tripDate, 1, 12);
		saveSnapshot("PAR", "LIS", CabinClass.BUSINESS, "50.00", tripDate, 1, 12);

		// Two snapshots on day -10: daily MIN keeps 100.40.
		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "150.00", tripDate, 10, 12);
		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "100.40", tripDate, 10, 13);

		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "120.00", tripDate, 9, 12);
		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "140.00", tripDate, 8, 12);
		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "160.00", tripDate, 7, 12);
		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "180.00", tripDate, 6, 12);
		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "200.00", tripDate, 5, 12);
		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "220.00", tripDate, 4, 12);
		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "240.00", tripDate, 3, 12);
		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "200.00", tripDate, 2, 12);
		saveSnapshot("PAR", "LIS", CabinClass.ECONOMY, "210.00", tripDate, 1, 12);

		Instant since = Instant.now().minus(Duration.ofDays(30));
		List<PriceSnapshotRepository.DailyPriceTrendRow> rows =
				priceSnapshotRepository.findDailyPriceTrends("PAR", "LIS", "ECONOMY", since);

		assertThat(rows).hasSize(10);
		PriceSnapshotRepository.DailyPriceTrendRow first = rows.getFirst();
		assertThat(first.getSnapshotDate()).isEqualTo(today.minusDays(10));
		assertThat(first.getDailyMinPrice()).isEqualByComparingTo("100.40");
		assertThat(first.getRollingAvg7d()).isEqualByComparingTo("100.40");
		assertThat(first.getDeltaFromPrevious()).isNull();
		assertThat(first.getAvgWindow()).isEqualByComparingTo("177.04");
		assertThat(first.getMinWindow()).isEqualByComparingTo("100.40");
		assertThat(first.getMaxWindow()).isEqualByComparingTo("240.00");
		assertThat(first.getSampleCount()).isEqualTo(10);

		// LAG delta: 120.00 - 100.40.
		assertThat(rows.get(1).getDeltaFromPrevious()).isEqualByComparingTo("19.60");

		// 7-day rolling average at day -4 excludes day -10 and rounds half-up to 2 decimals:
		// (100.40 + 120 + 140 + 160 + 180 + 200 + 220) / 7 = 160.057... -> 160.06
		PriceSnapshotRepository.DailyPriceTrendRow dayMinus4 = rows.get(6);
		assertThat(dayMinus4.getSnapshotDate()).isEqualTo(today.minusDays(4));
		assertThat(dayMinus4.getRollingAvg7d()).isEqualByComparingTo("160.06");

		// Latest row (day -1): rolling avg of days -7..-1 = 1410 / 7 = 201.428... -> 201.43
		PriceSnapshotRepository.DailyPriceTrendRow last = rows.getLast();
		assertThat(last.getSnapshotDate()).isEqualTo(today.minusDays(1));
		assertThat(last.getDailyMinPrice()).isEqualByComparingTo("210.00");
		assertThat(last.getRollingAvg7d()).isEqualByComparingTo("201.43");
		assertThat(last.getDeltaFromPrevious()).isEqualByComparingTo("10.00");
		assertThat(last.getAvgWindow()).isEqualByComparingTo("177.04");
		assertThat(last.getSampleCount()).isEqualTo(10);

		// Service aggregates the SQL rows and derives the verdict consistently.
		PriceTrendResponse goodDeal = priceSnapshotService.getPriceTrend(
				"par", "lis", CabinClass.ECONOMY, new BigDecimal("150.00"), 30);
		assertThat(goodDeal.sampleCount()).isEqualTo(10);
		assertThat(goodDeal.avgPrice()).isEqualByComparingTo("177.04");
		assertThat(goodDeal.minPrice()).isEqualByComparingTo("100.40");
		assertThat(goodDeal.maxPrice()).isEqualByComparingTo("240.00");
		assertThat(goodDeal.rollingAvg7d()).isEqualByComparingTo("201.43");
		assertThat(goodDeal.deltaFromAvg()).isEqualByComparingTo("-27.04");
		assertThat(goodDeal.deltaPercent()).isEqualByComparingTo("-15.3");
		assertThat(goodDeal.verdict()).isEqualTo(PriceVerdict.GOOD_DEAL);
		assertThat(goodDeal.points()).hasSize(10);
		assertThat(goodDeal.points().getFirst().date()).isEqualTo(today.minusDays(10));
		assertThat(goodDeal.points().getFirst().deltaFromPrevious()).isNull();
		assertThat(goodDeal.points().getLast().deltaFromPrevious()).isEqualByComparingTo("10.00");

		PriceTrendResponse fair = priceSnapshotService.getPriceTrend(
				"PAR", "LIS", CabinClass.ECONOMY, new BigDecimal("177.04"), 30);
		assertThat(fair.verdict()).isEqualTo(PriceVerdict.FAIR);

		PriceTrendResponse high = priceSnapshotService.getPriceTrend(
				"PAR", "LIS", CabinClass.ECONOMY, new BigDecimal("240.00"), 30);
		assertThat(high.verdict()).isEqualTo(PriceVerdict.HIGH);
	}

	@Test
	void enforcesOwnerIsolationAndCascadeDeleteOnPostgres() throws Exception {
		AuthContext alice = register("alice@tripmint.dev");
		AuthContext bob = register("bob@tripmint.dev");
		Long aliceSearchId = createSavedSearchViaApi(alice.token());
		Long alertId = priceAlertRepository.save(new PriceAlert(
				alice.userId(), aliceSearchId, LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 15),
				new BigDecimal("160.00"), new BigDecimal("148.50"), "EUR", "TAP Air Portugal", false,
				Instant.now())).getId();

		mockMvc.perform(patch("/api/v1/saved-searches/{id}", aliceSearchId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "label": "hijack" }
								"""))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));

		mockMvc.perform(delete("/api/v1/saved-searches/{id}", aliceSearchId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.token()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));

		mockMvc.perform(patch("/api/v1/alerts/{id}/read", alertId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.token()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));

		assertThat(savedSearchRepository.findById(aliceSearchId)).isPresent();
		assertThat(priceAlertRepository.findById(alertId).orElseThrow().isRead()).isFalse();

		mockMvc.perform(delete("/api/v1/saved-searches/{id}", aliceSearchId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.token()))
				.andExpect(status().isNoContent());

		assertThat(savedSearchRepository.findById(aliceSearchId)).isEmpty();
		assertThat(priceAlertRepository.findById(alertId)).isEmpty();
		Long remainingAlerts = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM price_alerts WHERE saved_search_id = ?", Long.class, aliceSearchId);
		assertThat(remainingAlerts).isZero();
	}

	@Test
	void rollsBackAlertEvaluationAtomicallyWhenNotifierFails() throws Exception {
		AuthContext alice = register("alice@tripmint.dev");
		SavedSearch saved = savedSearchRepository.save(new SavedSearch(
				alice.userId(), "Trip", SearchMode.FIXED, "PAR", "LIS",
				LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 15),
				null, null, null, 1, CabinClass.ECONOMY, 1, new BigDecimal("160.00"), Instant.now()));

		doThrow(new IllegalStateException("simulated notifier failure"))
				.when(alertNotifier).notify(any(PriceAlert.class));

		EvaluationResult result = new EvaluationResult(
				new BigDecimal("120.00"), "EUR", "TAP Air Portugal", "stub",
				LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 15));

		assertThatThrownBy(() -> alertEvaluationService.recordCheckAndNotify(saved.getId(), result))
				.isInstanceOf(IllegalStateException.class)
				.hasMessage("simulated notifier failure");

		assertThat(priceSnapshotRepository.count()).isZero();
		assertThat(priceAlertRepository.count()).isZero();
		SavedSearch reloaded = savedSearchRepository.findById(saved.getId()).orElseThrow();
		assertThat(reloaded.getLastCheckedPrice()).isNull();
		assertThat(reloaded.getLastCheckedAt()).isNull();
		Long snapshotRows = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM price_snapshots", Long.class);
		assertThat(snapshotRows).isZero();
	}

	private void saveSnapshot(
			String origin,
			String destination,
			CabinClass cabinClass,
			String price,
			LocalDate tripDate,
			int daysAgo,
			int hourUtc) {
		LocalDate day = LocalDate.now(ZoneOffset.UTC).minusDays(daysAgo);
		Instant recordedAt = day.atTime(hourUtc, 0).toInstant(ZoneOffset.UTC);
		priceSnapshotRepository.save(new PriceSnapshot(
				origin, destination, tripDate, tripDate.plusDays(5), cabinClass,
				new BigDecimal(price), "EUR", "stub", SnapshotSource.SEARCH, recordedAt));
	}

	private Long createSavedSearchViaApi(String token) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/v1/saved-searches")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(FIXED_PAYLOAD))
				.andExpect(status().isCreated())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
	}

	private AuthContext register(String email) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "email": "%s", "password": "StrongPassword123", "displayName": "User" }
								""".formatted(email)))
				.andExpect(status().isCreated())
				.andReturn();
		JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
		return new AuthContext(body.get("accessToken").asText(), body.get("user").get("id").asLong());
	}

	private record AuthContext(String token, Long userId) {
	}
}
