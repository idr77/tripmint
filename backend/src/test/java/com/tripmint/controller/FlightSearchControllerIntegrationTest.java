package com.tripmint.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmint.model.SearchLog;
import com.tripmint.repository.SearchLogRepository;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "tripmint.flight-provider.type=stub")
@AutoConfigureMockMvc
class FlightSearchControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private SearchLogRepository searchLogRepository;

	@Test
	void searchesFlightsAndPersistsSearchLogInDatabase() throws Exception {
		LocalDate departure = LocalDate.now(ZoneOffset.UTC).plusDays(14);
		LocalDate returnDate = departure.plusDays(5);
		long countBefore = searchLogRepository.count();

		String payload = """
				{
				  "origin": "cdg",
				  "destination": "lis",
				  "departureDate": "%s",
				  "returnDate": "%s",
				  "passengers": 1,
				  "maxBudget": 260.00,
				  "cabinClass": "ECONOMY"
				}
				""".formatted(departure, returnDate);

		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.meta.origin").value("CDG"))
				.andExpect(jsonPath("$.meta.destination").value("LIS"))
				.andExpect(jsonPath("$.meta.provider").value("stub"))
				.andExpect(jsonPath("$.meta.totalReturned").value(3))
				.andExpect(jsonPath("$.meta.filteredOutByBudget").value(1))
				.andExpect(jsonPath("$.meta.cheapestAvailablePrice").value(156.63))
				.andExpect(jsonPath("$.offers.length()").value(3))
				.andExpect(jsonPath("$.offers[0].totalAmount").value(156.63))
				.andExpect(jsonPath("$.offers[0].slices.length()").value(2))
				.andExpect(jsonPath("$.offers[0].slices[0].direction").value("OUTBOUND"))
				.andExpect(jsonPath("$.offers[0].slices[1].direction").value("INBOUND"));

		List<SearchLog> logs = searchLogRepository.findAll();
		assertThat(logs).hasSize((int) countBefore + 1);
		SearchLog latest = logs.stream().max(Comparator.comparing(SearchLog::getId)).orElseThrow();
		assertThat(latest.getOriginCode()).isEqualTo("CDG");
		assertThat(latest.getDestinationCode()).isEqualTo("LIS");
		assertThat(latest.getDepartureDate()).isEqualTo(departure);
		assertThat(latest.getReturnDate()).isEqualTo(returnDate);
		assertThat(latest.getPassengers()).isEqualTo(1);
		assertThat(latest.getResultsCount()).isEqualTo(3);
		assertThat(latest.getProvider()).isEqualTo("stub");
	}

	@Test
	void returnsBudgetFeedbackWhenAllOffersExceedBudget() throws Exception {
		LocalDate departure = LocalDate.now(ZoneOffset.UTC).plusDays(20);
		String payload = """
				{
				  "origin": "CDG",
				  "destination": "LIS",
				  "departureDate": "%s",
				  "passengers": 1,
				  "maxBudget": 50.00
				}
				""".formatted(departure);

		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.offers.length()").value(0))
				.andExpect(jsonPath("$.meta.totalReturned").value(0))
				.andExpect(jsonPath("$.meta.filteredOutByBudget").value(4))
				.andExpect(jsonPath("$.meta.cheapestAvailablePrice").value(89.50));
	}

	@Test
	void returnsEmptyResponseOnSandboxEmptyRoute() throws Exception {
		LocalDate departure = LocalDate.now(ZoneOffset.UTC).plusDays(10);
		String payload = """
				{
				  "origin": "PVD",
				  "destination": "RAI",
				  "departureDate": "%s",
				  "passengers": 1
				}
				""".formatted(departure);

		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.offers.length()").value(0))
				.andExpect(jsonPath("$.meta.totalReturned").value(0))
				.andExpect(jsonPath("$.meta.filteredOutByBudget").value(0))
				.andExpect(jsonPath("$.meta.cheapestAvailablePrice").doesNotExist());
	}

	@Test
	void returns504StructuredApiErrorOnSimulatedTimeoutRoute() throws Exception {
		LocalDate departure = LocalDate.now(ZoneOffset.UTC).plusDays(10);
		String payload = """
				{
				  "origin": "STN",
				  "destination": "LHR",
				  "departureDate": "%s",
				  "passengers": 1
				}
				""".formatted(departure);

		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isGatewayTimeout())
				.andExpect(jsonPath("$.status").value(504))
				.andExpect(jsonPath("$.error").value("Gateway Timeout"))
				.andExpect(jsonPath("$.message").value("Flight provider timed out"))
				.andExpect(jsonPath("$.path").value("/api/v1/flights/search"));
	}

	@Test
	void rejectsInvalidSearchCriteriaWithDetailedFieldErrors() throws Exception {
		LocalDate yesterday = LocalDate.now(ZoneOffset.UTC).minusDays(1);
		LocalDate twoDaysAgo = yesterday.minusDays(1);

		String invalidPayload = """
				{
				  "origin": "CDG",
				  "destination": "CDG",
				  "departureDate": "%s",
				  "returnDate": "%s",
				  "passengers": 0,
				  "maxBudget": -10.00,
				  "maxStops": 5
				}
				""".formatted(yesterday, twoDaysAgo);

		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content(invalidPayload))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("Validation failed"))
				.andExpect(jsonPath("$.fieldErrors.destination").value("Destination must differ from origin"))
				.andExpect(jsonPath("$.fieldErrors.departureDate").isNotEmpty())
				.andExpect(jsonPath("$.fieldErrors.returnDate").value("Return date must be on or after departure date"))
				.andExpect(jsonPath("$.fieldErrors.passengers").isNotEmpty())
				.andExpect(jsonPath("$.fieldErrors.maxBudget").isNotEmpty())
				.andExpect(jsonPath("$.fieldErrors.maxStops").isNotEmpty());
	}

	@Test
	void rejectsMalformedIataCodeWith400() throws Exception {
		LocalDate departure = LocalDate.now(ZoneOffset.UTC).plusDays(5);
		String payload = """
				{
				  "origin": "12A",
				  "destination": "LIS",
				  "departureDate": "%s",
				  "passengers": 1
				}
				""".formatted(departure);

		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors.origin").value("Origin must be a 3-letter IATA code"));
	}
}
