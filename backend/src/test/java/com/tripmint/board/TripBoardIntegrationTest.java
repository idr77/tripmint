package com.tripmint.board;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmint.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = {
		"tripmint.alert.scheduler.enabled=false",
		"tripmint.jwt.secret=dHJpcG1pbnQtdGVzdC1qd3Qtc2VjcmV0LWtleS0xMjM0NTY3OA=="
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class TripBoardIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private TripBoardItemRepository tripBoardItemRepository;

	@Autowired
	private TripBoardRepository tripBoardRepository;

	@Autowired
	private UserRepository userRepository;

	@BeforeEach
	void cleanUp() {
		tripBoardItemRepository.deleteAll();
		tripBoardRepository.deleteAll();
		userRepository.deleteAll();
	}

	@Test
	void requiresAuthenticationForPrivateEndpoints() throws Exception {
		mockMvc.perform(get("/api/v1/boards"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));
	}

	@Test
	void performsFullBoardCrudFlow() throws Exception {
		AuthContext alice = register("alice@tripmint.dev");

		JsonNode created = createBoard(alice.token(), "Week-end Lisbonne");
		long boardId = created.get("id").asLong();
		assertThat(created.get("title").asText()).isEqualTo("Week-end Lisbonne");
		assertThat(created.get("shareToken").asText()).hasSize(32);
		assertThat(created.get("items").size()).isZero();

		MvcResult itemResult = mockMvc.perform(post("/api/v1/boards/{boardId}/items", boardId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(sampleItemJson("Vol direct TAP")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.label").value("Vol direct TAP"))
				.andExpect(jsonPath("$.mode").value("FLIGHT"))
				.andExpect(jsonPath("$.origin").value("PAR"))
				.andExpect(jsonPath("$.destination").value("LIS"))
				.andExpect(jsonPath("$.currency").value("EUR"))
				.andExpect(jsonPath("$.totalPrice").value(189.5))
				.andReturn();
		long itemId = objectMapper.readTree(itemResult.getResponse().getContentAsString()).get("id").asLong();

		mockMvc.perform(get("/api/v1/boards")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].items.length()").value(1))
				.andExpect(jsonPath("$[0].items[0].id").value(itemId));

		mockMvc.perform(delete("/api/v1/boards/{boardId}/items/{itemId}", boardId, itemId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.token()))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/boards")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].items.length()").value(0));

		mockMvc.perform(delete("/api/v1/boards/{boardId}", boardId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.token()))
				.andExpect(status().isNoContent());

		assertThat(tripBoardRepository.count()).isZero();
	}

	@Test
	void isolatesBoardsBetweenUsersWith404() throws Exception {
		AuthContext alice = register("alice@tripmint.dev");
		AuthContext bob = register("bob@tripmint.dev");

		JsonNode aliceBoard = createBoard(alice.token(), "Alice Board");
		long boardId = aliceBoard.get("id").asLong();

		mockMvc.perform(post("/api/v1/boards/{boardId}/items", boardId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(sampleItemJson("Bob intrusion")))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("Resource not found"));

		mockMvc.perform(delete("/api/v1/boards/{boardId}", boardId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + bob.token()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("Resource not found"));
	}

	@Test
	void exposesPublicBoardReadOnlyByShareTokenWithoutJwt() throws Exception {
		AuthContext alice = register("alice@tripmint.dev");
		JsonNode board = createBoard(alice.token(), "Voyage partagé");
		long boardId = board.get("id").asLong();
		String shareToken = board.get("shareToken").asText();

		mockMvc.perform(post("/api/v1/boards/{boardId}/items", boardId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(sampleItemJson("TGV + Hôtel")))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/boards/public/{shareToken}", shareToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Voyage partagé"))
				.andExpect(jsonPath("$.shareToken").value(shareToken))
				.andExpect(jsonPath("$.items.length()").value(1))
				.andExpect(jsonPath("$.items[0].label").value("TGV + Hôtel"));

		mockMvc.perform(get("/api/v1/boards/public/unknown-token"))
				.andExpect(status().isNotFound());
	}

	@Test
	void returns409WhenExceedingMaxSixItemsPerBoard() throws Exception {
		AuthContext alice = register("alice@tripmint.dev");
		long boardId = createBoard(alice.token(), "Full board").get("id").asLong();

		for (int i = 1; i <= TripBoardService.MAX_ITEMS_PER_BOARD; i++) {
			mockMvc.perform(post("/api/v1/boards/{boardId}/items", boardId)
							.header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.token())
							.contentType(MediaType.APPLICATION_JSON)
							.content(sampleItemJson("Option " + i)))
					.andExpect(status().isCreated());
		}

		mockMvc.perform(post("/api/v1/boards/{boardId}/items", boardId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(sampleItemJson("Option 7")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409));
	}

	@Test
	void returns400OnInvalidBoardAndItemPayloads() throws Exception {
		AuthContext alice = register("alice@tripmint.dev");

		mockMvc.perform(post("/api/v1/boards")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "title": "   " }
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors.title").exists());

		long boardId = createBoard(alice.token(), "Validation board").get("id").asLong();
		mockMvc.perform(post("/api/v1/boards/{boardId}/items", boardId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + alice.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
									"label": "Bad route",
									"mode": "FLIGHT",
									"origin": "PA",
									"destination": "LIS",
									"departureDate": "2027-06-10",
									"carrierName": "TAP",
									"totalPrice": 120.00,
									"durationMinutes": 150
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors.origin").exists());
	}

	private JsonNode createBoard(String token, String title) throws Exception {
		MvcResult result = mockMvc.perform(post("/api/v1/boards")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{ "title": "%s" }
								""".formatted(title)))
				.andExpect(status().isCreated())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString());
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

	private static String sampleItemJson(String label) {
		return """
				{
					"label": "%s",
					"mode": "flight",
					"origin": "par",
					"destination": "lis",
					"departureDate": "2027-05-12",
					"returnDate": "2027-05-16",
					"carrierName": "TAP Air Portugal",
					"totalPrice": 189.50,
					"currency": "eur",
					"durationMinutes": 155,
					"stops": 0,
					"co2Kg": 112.4,
					"bookingUrl": "https://example.com/book"
				}
				""".formatted(label);
	}

	private record AuthContext(String token, Long userId) {
	}
}
