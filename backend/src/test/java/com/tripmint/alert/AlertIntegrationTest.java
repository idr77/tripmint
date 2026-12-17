package com.tripmint.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmint.common.CabinClass;
import com.tripmint.search.SearchMode;
import com.tripmint.user.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class AlertIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private SavedSearchRepository savedSearchRepository;

	@Autowired
	private PriceAlertRepository priceAlertRepository;

	@Autowired
	private UserRepository userRepository;

	@BeforeEach
	void cleanUp() {
		priceAlertRepository.deleteAll();
		savedSearchRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	void requiresAuthentication() throws Exception {
		mockMvc.perform(get("/api/v1/alerts"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.path").value("/api/v1/alerts"));
	}

	@Test
	void returnsAlertsWithExactContractShape() throws Exception {
		AuthContext auth = register("alice@tripmint.dev");
		SavedSearch saved = savedSearchRepository.save(fixedSearch(auth.userId()));
		priceAlertRepository.save(new PriceAlert(
				auth.userId(), saved.getId(), LocalDate.of(2027, 3, 12), LocalDate.of(2027, 3, 17),
				new BigDecimal("160.00"), new BigDecimal("148.50"), "EUR", "TAP Air Portugal", false,
				Instant.parse("2026-12-10T06:00:12Z")));

		mockMvc.perform(get("/api/v1/alerts")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.unreadCount").value(1))
				.andExpect(jsonPath("$.alerts.length()").value(1))
				.andExpect(jsonPath("$.alerts[0].id").isNumber())
				.andExpect(jsonPath("$.alerts[0].savedSearchId").value(saved.getId()))
				.andExpect(jsonPath("$.alerts[0].savedSearchLabel").value("Trip"))
				.andExpect(jsonPath("$.alerts[0].origin").value("PAR"))
				.andExpect(jsonPath("$.alerts[0].destination").value("LIS"))
				.andExpect(jsonPath("$.alerts[0].departureDate").value("2027-03-12"))
				.andExpect(jsonPath("$.alerts[0].returnDate").value("2027-03-17"))
				.andExpect(jsonPath("$.alerts[0].targetPrice").value(160.0))
				.andExpect(jsonPath("$.alerts[0].observedPrice").value(148.5))
				.andExpect(jsonPath("$.alerts[0].currency").value("EUR"))
				.andExpect(jsonPath("$.alerts[0].airlineName").value("TAP Air Portugal"))
				.andExpect(jsonPath("$.alerts[0].read").value(false))
				.andExpect(jsonPath("$.alerts[0].triggeredAt").isNotEmpty());
	}

	@Test
	void filtersUnreadAlertsWithUnreadOnly() throws Exception {
		AuthContext auth = register("alice@tripmint.dev");
		SavedSearch saved = savedSearchRepository.save(fixedSearch(auth.userId()));
		priceAlertRepository.save(new PriceAlert(
				auth.userId(), saved.getId(), LocalDate.of(2027, 3, 12), null,
				new BigDecimal("160.00"), new BigDecimal("148.50"), "EUR", "TAP", false, Instant.now()));
		priceAlertRepository.save(new PriceAlert(
				auth.userId(), saved.getId(), LocalDate.of(2027, 3, 12), null,
				new BigDecimal("160.00"), new BigDecimal("150.00"), "EUR", "TAP", true, Instant.now()));

		mockMvc.perform(get("/api/v1/alerts")
						.param("unreadOnly", "true")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.unreadCount").value(1))
				.andExpect(jsonPath("$.alerts.length()").value(1))
				.andExpect(jsonPath("$.alerts[0].read").value(false));
	}

	@Test
	void markReadReturns200AndFlipsReadFlag() throws Exception {
		AuthContext auth = register("alice@tripmint.dev");
		SavedSearch saved = savedSearchRepository.save(fixedSearch(auth.userId()));
		PriceAlert alert = priceAlertRepository.save(new PriceAlert(
				auth.userId(), saved.getId(), LocalDate.of(2027, 3, 12), null,
				new BigDecimal("160.00"), new BigDecimal("148.50"), "EUR", "TAP", false, Instant.now()));

		mockMvc.perform(patch("/api/v1/alerts/{id}/read", alert.getId())
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(alert.getId()))
				.andExpect(jsonPath("$.read").value(true));

		assertThat(priceAlertRepository.findById(alert.getId()).orElseThrow().isRead()).isTrue();
	}

	@Test
	void markReadReturns404ForAnotherUsersAlert() throws Exception {
		AuthContext alice = register("alice@tripmint.dev");
		AuthContext bob = register("bob@tripmint.dev");
		SavedSearch saved = savedSearchRepository.save(fixedSearch(alice.userId()));
		PriceAlert alert = priceAlertRepository.save(new PriceAlert(
				alice.userId(), saved.getId(), LocalDate.of(2027, 3, 12), null,
				new BigDecimal("160.00"), new BigDecimal("148.50"), "EUR", "TAP", false, Instant.now()));

		mockMvc.perform(patch("/api/v1/alerts/{id}/read", alert.getId())
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.token()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("Resource not found"));
	}

	@Test
	void markAllReadReturns204AndMarksEveryAlertRead() throws Exception {
		AuthContext auth = register("alice@tripmint.dev");
		SavedSearch saved = savedSearchRepository.save(fixedSearch(auth.userId()));
		priceAlertRepository.save(new PriceAlert(
				auth.userId(), saved.getId(), LocalDate.of(2027, 3, 12), null,
				new BigDecimal("160.00"), new BigDecimal("148.50"), "EUR", "TAP", false, Instant.now()));
		priceAlertRepository.save(new PriceAlert(
				auth.userId(), saved.getId(), LocalDate.of(2027, 3, 13), null,
				new BigDecimal("160.00"), new BigDecimal("150.00"), "EUR", "TAP", false, Instant.now()));

		mockMvc.perform(patch("/api/v1/alerts/read-all")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token()))
				.andExpect(status().isNoContent());

		assertThat(priceAlertRepository.findAll()).allSatisfy(alert -> assertThat(alert.isRead()).isTrue());
	}

	private AuthContext register(String email) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(org.springframework.http.MediaType.APPLICATION_JSON)
						.content("""
								{ "email": "%s", "password": "StrongPassword123", "displayName": "User" }
								""".formatted(email)))
				.andExpect(status().isCreated())
				.andReturn();
		JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
		return new AuthContext(body.get("accessToken").asText(), body.get("user").get("id").asLong());
	}

	private static SavedSearch fixedSearch(Long userId) {
		return new SavedSearch(
				userId, "Trip", SearchMode.FIXED, "PAR", "LIS",
				LocalDate.of(2027, 3, 12), LocalDate.of(2027, 3, 17),
				null, null, null, 1, CabinClass.ECONOMY, 1, new BigDecimal("160.00"), Instant.now());
	}

	private record AuthContext(String token, Long userId) {
	}
}
