package com.tripmint.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmint.user.UserRepository;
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
class SearchHistoryIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private SearchLogRepository searchLogRepository;

	@Autowired
	private UserRepository userRepository;

	@BeforeEach
	void cleanUp() {
		searchLogRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	void requiresAuthentication() throws Exception {
		mockMvc.perform(get("/api/v1/search-history"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));

		mockMvc.perform(delete("/api/v1/search-history/1"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));

		mockMvc.perform(delete("/api/v1/search-history"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));
	}

	@Test
	void recordsAuthenticatedSearchesOnlyAndEnforcesOwnerIsolation() throws Exception {
		String aliceToken = register("alice@tripmint.dev");
		String bobToken = register("bob@tripmint.dev");

		LocalDate dep = LocalDate.now().plusDays(30);
		LocalDate ret = dep.plusDays(7);
		String fixedBody = """
				{
				  "origin": "CDG",
				  "destination": "LIS",
				  "departureDate": "%s",
				  "returnDate": "%s",
				  "passengers": 1,
				  "cabinClass": "ECONOMY",
				  "maxStops": 1,
				  "maxBudget": 400.00
				}
				""".formatted(dep, ret);

		// Anonymous search: logged in search_logs with user_id = NULL, invisible in history API.
		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content(fixedBody))
				.andExpect(status().isOk());

		// Authenticated fixed search for Alice.
		mockMvc.perform(post("/api/v1/flights/search")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(fixedBody))
				.andExpect(status().isOk());

		// Authenticated flexible search for Alice.
		String flexBody = """
				{
				  "origin": "PAR",
				  "destination": "LIS",
				  "windowStartDate": "%s",
				  "windowEndDate": "%s",
				  "stayDurationDays": 4,
				  "passengers": 1,
				  "cabinClass": "ECONOMY",
				  "maxStops": 1,
				  "maxBudget": 400.00
				}
				""".formatted(dep, dep.plusDays(6));
		mockMvc.perform(post("/api/v1/flights/search/flexible")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(flexBody))
				.andExpect(status().isOk());

		assertThat(searchLogRepository.count()).isEqualTo(3);

		// Alice sees her 2 entries only (flexible most recent, then fixed).
		MvcResult aliceHistory = mockMvc.perform(get("/api/v1/search-history")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.entries.length()").value(2))
				.andExpect(jsonPath("$.entries[0].searchMode").value("FLEXIBLE"))
				.andExpect(jsonPath("$.entries[0].stayDurationDays").value(4))
				.andExpect(jsonPath("$.entries[0].departureDate").doesNotExist())
				.andExpect(jsonPath("$.entries[1].searchMode").value("FIXED"))
				.andExpect(jsonPath("$.entries[1].origin").value("CDG"))
				.andExpect(jsonPath("$.entries[1].cabinClass").value("ECONOMY"))
				.andExpect(jsonPath("$.entries[1].maxStops").value(1))
				.andReturn();

		long firstEntryId = objectMapper.readTree(aliceHistory.getResponse().getContentAsString())
				.get("entries").get(0).get("id").asLong();

		// Bob sees empty history and gets 404 when trying to delete Alice's entry.
		mockMvc.perform(get("/api/v1/search-history")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.entries.length()").value(0));

		mockMvc.perform(delete("/api/v1/search-history/{id}", firstEntryId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + bobToken))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));

		// Alice deletes one entry, then clears the rest.
		mockMvc.perform(delete("/api/v1/search-history/{id}", firstEntryId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/search-history")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.entries.length()").value(1));

		mockMvc.perform(delete("/api/v1/search-history")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/search-history")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + aliceToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.entries.length()").value(0));

		// Anonymous search log row is preserved untouched.
		assertThat(searchLogRepository.count()).isEqualTo(1);
		assertThat(searchLogRepository.findAll().getFirst().getUserId()).isNull();
	}

	private String register(String email) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "email": "%s", "password": "StrongPassword123", "displayName": "User" }
								""".formatted(email)))
				.andExpect(status().isCreated())
				.andReturn();
		JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
		return body.get("accessToken").asText();
	}
}
