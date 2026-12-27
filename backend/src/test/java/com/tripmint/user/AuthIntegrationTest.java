package com.tripmint.user;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
class AuthIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private UserRepository userRepository;

	@BeforeEach
	void cleanUsers() {
		userRepository.deleteAll();
	}

	@Test
	void registerReturns201ThenMeWorksWithBearerToken() throws Exception {
		MvcResult registerResult = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "Alice@TripMint.dev",
								  "password": "StrongPassword123",
								  "displayName": "Alice"
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresAt").isNotEmpty())
				.andExpect(jsonPath("$.user.id").isNumber())
				.andExpect(jsonPath("$.user.email").value("alice@tripmint.dev"))
				.andExpect(jsonPath("$.user.displayName").value("Alice"))
				.andExpect(jsonPath("$.user.role").value("USER"))
				.andReturn();

		JsonNode body = objectMapper.readTree(registerResult.getResponse().getContentAsString());
		String token = body.get("accessToken").asText();

		mockMvc.perform(get("/api/v1/auth/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("alice@tripmint.dev"))
				.andExpect(jsonPath("$.displayName").value("Alice"))
				.andExpect(jsonPath("$.role").value("USER"))
				.andExpect(jsonPath("$.createdAt").isNotEmpty());
	}

	@Test
	void registerRejectsDuplicateEmailWith409ApiError() throws Exception {
		String payload = """
				{
				  "email": "alice@tripmint.dev",
				  "password": "StrongPassword123",
				  "displayName": "Alice"
				}
				""";
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload.replace("alice@tripmint.dev", "ALICE@tripmint.dev")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.message").value("An account with this email already exists"))
				.andExpect(jsonPath("$.path").value("/api/v1/auth/register"));
	}

	@Test
	void registerValidationErrorsReturn400WithFieldErrors() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "not-an-email",
								  "password": "short",
								  "displayName": " "
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors.email").exists())
				.andExpect(jsonPath("$.fieldErrors.password").exists())
				.andExpect(jsonPath("$.fieldErrors.displayName").exists());
	}

	@Test
	void loginReturns200ForValidCredentialsAnd401ForInvalidOnesWithSameMessage() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "alice@tripmint.dev",
								  "password": "StrongPassword123",
								  "displayName": "Alice"
								}
								"""))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "alice@tripmint.dev",
								  "password": "StrongPassword123"
								}
								"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken").isNotEmpty())
				.andExpect(jsonPath("$.user.email").value("alice@tripmint.dev"));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "alice@tripmint.dev",
								  "password": "WrongPassword"
								}
								"""))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.message").value("Invalid email or password"));

		mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "unknown@tripmint.dev",
								  "password": "StrongPassword123"
								}
								"""))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("Invalid email or password"));
	}

	@Test
	void meAndProtectedResourcesRequireValidBearerToken() throws Exception {
		mockMvc.perform(get("/api/v1/auth/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.message").value("Authentication required"))
				.andExpect(jsonPath("$.path").value("/api/v1/auth/me"));

		mockMvc.perform(get("/api/v1/auth/me")
						.header(HttpHeaders.AUTHORIZATION, "Bearer invalid.token.value"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));

		mockMvc.perform(get("/api/v1/saved-searches"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.path").value("/api/v1/saved-searches"));
	}

	@Test
	void authenticatedUnknownEndpointReturnsStructuredNotFound() throws Exception {
		MvcResult registerResult = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "email": "alice@tripmint.dev",
								  "password": "StrongPassword123",
								  "displayName": "Alice"
								}
								"""))
				.andExpect(status().isCreated())
				.andReturn();
		String token = objectMapper.readTree(registerResult.getResponse().getContentAsString())
				.get("accessToken")
				.asText();

		mockMvc.perform(get("/api/v1/does-not-exist")
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.path").value("/api/v1/does-not-exist"));
	}

	@Test
	void publicEndpointsRemainAccessibleWithoutAuthentication() throws Exception {
		mockMvc.perform(get("/api/v1/health"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/airports").param("q", "par"))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "origin": "CDG",
								  "destination": "LIS",
								  "departureDate": "2027-01-15",
								  "passengers": 1,
								  "cabinClass": "ECONOMY"
								}
								"""))
				.andExpect(status().isOk());
	}
}
