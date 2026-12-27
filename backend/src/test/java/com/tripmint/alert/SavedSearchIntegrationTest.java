package com.tripmint.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class SavedSearchIntegrationTest {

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
		mockMvc.perform(get("/api/v1/saved-searches"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.message").value("Authentication required"))
				.andExpect(jsonPath("$.path").value("/api/v1/saved-searches"));

		mockMvc.perform(post("/api/v1/saved-searches")
						.contentType(MediaType.APPLICATION_JSON)
						.content(FIXED_PAYLOAD))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));
	}

	@Test
	void createsFixedSavedSearch() throws Exception {
		String token = register("alice@tripmint.dev").token();

		mockMvc.perform(post("/api/v1/saved-searches")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(FIXED_PAYLOAD))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNumber())
				.andExpect(jsonPath("$.label").value("Lisbonne printemps"))
				.andExpect(jsonPath("$.searchMode").value("FIXED"))
				.andExpect(jsonPath("$.origin").value("PAR"))
				.andExpect(jsonPath("$.destination").value("LIS"))
				.andExpect(jsonPath("$.departureDate").value("2027-03-10"))
				.andExpect(jsonPath("$.targetPrice").value(160.0))
				.andExpect(jsonPath("$.active").value(true))
				.andExpect(jsonPath("$.unreadAlertsCount").value(0));
	}

	@Test
	void createsFlexibleSavedSearch() throws Exception {
		String token = register("alice@tripmint.dev").token();

		mockMvc.perform(post("/api/v1/saved-searches")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "label": "Lisbonne printemps",
								  "searchMode": "FLEXIBLE",
								  "origin": "PAR",
								  "destination": "LIS",
								  "windowStartDate": "2027-03-10",
								  "windowEndDate": "2027-03-20",
								  "stayDurationDays": 5,
								  "passengers": 1,
								  "cabinClass": "ECONOMY",
								  "maxStops": 1,
								  "targetPrice": 160.00
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.searchMode").value("FLEXIBLE"))
				.andExpect(jsonPath("$.windowStartDate").value("2027-03-10"))
				.andExpect(jsonPath("$.windowEndDate").value("2027-03-20"))
				.andExpect(jsonPath("$.stayDurationDays").value(5));
	}

	@Test
	void rejectsInvalidSearchWithFieldErrors() throws Exception {
		String token = register("alice@tripmint.dev").token();

		mockMvc.perform(post("/api/v1/saved-searches")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "label": "Missing departure",
								  "searchMode": "FIXED",
								  "origin": "PAR",
								  "destination": "LIS",
								  "passengers": 1
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors.departureDate").value("Departure date is required"));
	}

	@Test
	void rejectsWhenQuotaReached() throws Exception {
		AuthContext auth = register("alice@tripmint.dev");
		for (int i = 0; i < 20; i++) {
			savedSearchRepository.save(fixedSearch(auth.userId(), "Trip " + i));
		}

		mockMvc.perform(post("/api/v1/saved-searches")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(FIXED_PAYLOAD))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("Maximum number of saved searches (20) reached"));
	}

	@Test
	void listsSearchesWithUnreadCountEnrichment() throws Exception {
		AuthContext auth = register("alice@tripmint.dev");
		Long id = createViaApi(auth.token());

		priceAlertRepository.save(new PriceAlert(
				auth.userId(), id, LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 15),
				new BigDecimal("160.00"), new BigDecimal("148.50"), "EUR", "TAP Air Portugal", false,
				Instant.now()));

		mockMvc.perform(get("/api/v1/saved-searches")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(id))
				.andExpect(jsonPath("$[0].unreadAlertsCount").value(1))
				.andExpect(jsonPath("$[0].lastCheckedPrice").doesNotExist())
				.andExpect(jsonPath("$[0].createdAt").isNotEmpty());
	}

	@Test
	void patchUpdatesLabelTargetPriceAndActive() throws Exception {
		AuthContext auth = register("alice@tripmint.dev");
		Long id = createViaApi(auth.token());

		mockMvc.perform(patch("/api/v1/saved-searches/{id}", id)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "label": "New label", "targetPrice": 150.00, "active": false }
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.label").value("New label"))
				.andExpect(jsonPath("$.targetPrice").value(150.0))
				.andExpect(jsonPath("$.active").value(false));
	}

	@Test
	void patchAndDeleteReturn404ForAnotherUsersResource() throws Exception {
		AuthContext alice = register("alice@tripmint.dev");
		AuthContext bob = register("bob@tripmint.dev");
		Long aliceSearchId = createViaApi(alice.token());

		mockMvc.perform(patch("/api/v1/saved-searches/{id}", aliceSearchId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
							{ "label": "hijack" }
							"""))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.message").value("Resource not found"));

		mockMvc.perform(delete("/api/v1/saved-searches/{id}", aliceSearchId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.token()))
				.andExpect(status().isNotFound());
	}

	@Test
	void deleteReturns204AndCascadesAlerts() throws Exception {
		AuthContext auth = register("alice@tripmint.dev");
		Long id = createViaApi(auth.token());
		priceAlertRepository.save(new PriceAlert(
				auth.userId(), id, LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 15),
				new BigDecimal("160.00"), new BigDecimal("148.50"), "EUR", "TAP Air Portugal", false,
				Instant.now()));

		mockMvc.perform(delete("/api/v1/saved-searches/{id}", id)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token()))
				.andExpect(status().isNoContent());

		assertThat(savedSearchRepository.findById(id)).isEmpty();
		assertThat(priceAlertRepository.findAll()).isEmpty();
	}

	private Long createViaApi(String token) throws Exception {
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

	private static SavedSearch fixedSearch(Long userId, String label) {
		return new SavedSearch(
				userId, label, SearchMode.FIXED, "PAR", "LIS",
				LocalDate.of(2027, 3, 10), LocalDate.of(2027, 3, 15),
				null, null, null, 1, CabinClass.ECONOMY, 1, new BigDecimal("160.00"), Instant.now());
	}

	private record AuthContext(String token, Long userId) {
	}
}
