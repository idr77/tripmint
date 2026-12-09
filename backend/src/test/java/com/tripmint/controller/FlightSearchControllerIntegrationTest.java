package com.tripmint.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmint.model.SearchLog;
import com.tripmint.model.SearchMode;
import com.tripmint.repository.SearchLogRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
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
		LocalDate departure = LocalDate.now(ZoneOffset.UTC)
				.plusDays(14)
				.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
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
		assertThat(latest.getSearchMode()).isEqualTo(SearchMode.FIXED);
		assertThat(latest.getStayDurationDays()).isNull();
		assertThat(latest.getCheapestPrice()).isEqualByComparingTo("156.63");
	}

	@Test
	void searchesFlexibleDatesWithCityCodeCacheAndPersistsEnrichedSearchLog() throws Exception {
		LocalDate windowStart = LocalDate.now(ZoneOffset.UTC)
				.plusDays(21)
				.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
		LocalDate tuesday = windowStart.plusDays(1);
		LocalDate windowEnd = windowStart.plusDays(10);
		long countBefore = searchLogRepository.count();

		String payload = """
				{
				  "origin": "par",
				  "destination": "lis",
				  "windowStartDate": "%s",
				  "windowEndDate": "%s",
				  "stayDurationDays": 5,
				  "passengers": 1,
				  "maxBudget": 170.00,
				  "cabinClass": "ECONOMY"
				}
				""".formatted(windowStart, windowEnd);

		// 6 slots (Mon..Sat): Tue (140.96), Wed (144.10), Mon (156.63), Thu (162.89) <= 170.00;
		// Sat (172.29) and Fri (180.12) > 170.00 -> filteredOutByBudget = 2
		mockMvc.perform(post("/api/v1/flights/search/flexible")
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.meta.origin").value("PAR"))
				.andExpect(jsonPath("$.meta.destination").value("LIS"))
				.andExpect(jsonPath("$.meta.provider").value("stub"))
				.andExpect(jsonPath("$.meta.evaluatedSlots").value(6))
				.andExpect(jsonPath("$.meta.returnedSlots").value(4))
				.andExpect(jsonPath("$.meta.filteredOutByBudget").value(2))
				.andExpect(jsonPath("$.meta.failedSlots").value(0))
				.andExpect(jsonPath("$.meta.cheapestAvailableDepartureDate").value(tuesday.toString()))
				.andExpect(jsonPath("$.meta.cheapestAvailablePrice").value(140.96))
				.andExpect(jsonPath("$.slots.length()").value(4))
				.andExpect(jsonPath("$.slots[0].departureDate").value(tuesday.toString()))
				.andExpect(jsonPath("$.slots[0].returnDate").value(tuesday.plusDays(5).toString()))
				.andExpect(jsonPath("$.slots[0].budgetDelta").value(-29.04))
				.andExpect(jsonPath("$.slots[0].bestOffer.slices[0].origin").value("ORY"));

		SearchLog latest = searchLogRepository.findAll().stream()
				.max(Comparator.comparing(SearchLog::getId))
				.orElseThrow();
		assertThat(searchLogRepository.count()).isEqualTo(countBefore + 1);
		assertThat(latest.getOriginCode()).isEqualTo("PAR");
		assertThat(latest.getDestinationCode()).isEqualTo("LIS");
		assertThat(latest.getDepartureDate()).isEqualTo(windowStart);
		assertThat(latest.getReturnDate()).isEqualTo(windowEnd);
		assertThat(latest.getSearchMode()).isEqualTo(SearchMode.FLEXIBLE);
		assertThat(latest.getStayDurationDays()).isEqualTo(5);
		assertThat(latest.getResultsCount()).isEqualTo(4);
		assertThat(latest.getCheapestPrice()).isEqualByComparingTo("140.96");

		// Raising maxBudget on the exact same window must be served 100% from CachingFlightProvider
		String higherBudgetPayload = """
				{
				  "origin": "PAR",
				  "destination": "LIS",
				  "windowStartDate": "%s",
				  "windowEndDate": "%s",
				  "stayDurationDays": 5,
				  "passengers": 1,
				  "maxBudget": 200.00,
				  "cabinClass": "ECONOMY"
				}
				""".formatted(windowStart, windowEnd);

		mockMvc.perform(post("/api/v1/flights/search/flexible")
						.contentType(MediaType.APPLICATION_JSON)
						.content(higherBudgetPayload))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.meta.cacheHits").value(6))
				.andExpect(jsonPath("$.meta.returnedSlots").value(6))
				.andExpect(jsonPath("$.meta.filteredOutByBudget").value(0));
	}

	@Test
	void returnsBudgetFeedbackWhenAllOffersExceedBudget() throws Exception {
		LocalDate departure = LocalDate.now(ZoneOffset.UTC)
				.plusDays(28)
				.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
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
