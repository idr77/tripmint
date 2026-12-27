package com.tripmint.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmint.config.AppConfig;
import com.tripmint.exception.ExternalProviderException;
import com.tripmint.exception.GlobalExceptionHandler;
import com.tripmint.exception.ProviderTimeoutException;
import com.tripmint.service.FlexibleFlightSearchService;
import com.tripmint.service.FlightSearchService;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(FlightSearchController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({AppConfig.class, GlobalExceptionHandler.class})
class FlightSearchControllerWebMvcTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private FlightSearchService flightSearchService;

	@MockitoBean
	private FlexibleFlightSearchService flexibleFlightSearchService;

	@Test
	void translatesExternalProviderExceptionInto502ApiError() throws Exception {
		when(flightSearchService.search(any())).thenThrow(new ExternalProviderException("Duffel returned 500"));

		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPayload()))
				.andExpect(status().isBadGateway())
				.andExpect(jsonPath("$.status").value(502))
				.andExpect(jsonPath("$.error").value("Bad Gateway"))
				.andExpect(jsonPath("$.message").value("Flight provider returned an error"))
				.andExpect(jsonPath("$.path").value("/api/v1/flights/search"));
	}

	@Test
	void translatesProviderTimeoutExceptionInto504ApiError() throws Exception {
		when(flightSearchService.search(any())).thenThrow(new ProviderTimeoutException("Duffel read timeout"));

		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validPayload()))
				.andExpect(status().isGatewayTimeout())
				.andExpect(jsonPath("$.status").value(504))
				.andExpect(jsonPath("$.error").value("Gateway Timeout"))
				.andExpect(jsonPath("$.message").value("Flight provider timed out"));
	}

	@Test
	void returns400OnMalformedJsonBody() throws Exception {
		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{ invalid json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.message").value("Malformed request payload or invalid field format"));
	}

	@Test
	void rejectsFlexibleSearchExceedingSevenCombinationsWith400() throws Exception {
		LocalDate start = LocalDate.now(ZoneOffset.UTC).plusDays(7);
		LocalDate end = start.plusDays(10);
		String payload = """
				{
				  "origin": "PAR",
				  "destination": "LIS",
				  "windowStartDate": "%s",
				  "windowEndDate": "%s",
				  "passengers": 1
				}
				""".formatted(start, end);

		mockMvc.perform(post("/api/v1/flights/search/flexible")
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors.windowEndDate")
						.value("Flexible search is limited to 7 date combinations; please narrow your date window"));
	}

	@Test
	void rejectsFlexibleSearchWhenStayDurationExceedsWindowOrOriginEqualsDestination() throws Exception {
		LocalDate start = LocalDate.now(ZoneOffset.UTC).plusDays(7);
		LocalDate end = start.plusDays(3);
		String payload = """
				{
				  "origin": "PAR",
				  "destination": "PAR",
				  "windowStartDate": "%s",
				  "windowEndDate": "%s",
				  "stayDurationDays": 5,
				  "passengers": 1
				}
				""".formatted(start, end);

		mockMvc.perform(post("/api/v1/flights/search/flexible")
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors.destination").value("Destination must differ from origin"))
				.andExpect(jsonPath("$.fieldErrors.stayDurationDays").isNotEmpty());
	}

	@Test
	void translatesFlexibleSearchProviderFailuresInto502And504() throws Exception {
		when(flexibleFlightSearchService.searchFlexible(any()))
				.thenThrow(new ExternalProviderException("All failed"))
				.thenThrow(new ProviderTimeoutException("All timed out"));

		mockMvc.perform(post("/api/v1/flights/search/flexible")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validFlexiblePayload()))
				.andExpect(status().isBadGateway())
				.andExpect(jsonPath("$.status").value(502))
				.andExpect(jsonPath("$.path").value("/api/v1/flights/search/flexible"));

		mockMvc.perform(post("/api/v1/flights/search/flexible")
						.contentType(MediaType.APPLICATION_JSON)
						.content(validFlexiblePayload()))
				.andExpect(status().isGatewayTimeout())
				.andExpect(jsonPath("$.status").value(504));
	}

	private String validPayload() {
		LocalDate departure = LocalDate.now(ZoneOffset.UTC).plusDays(7);
		return """
				{
				  "origin": "CDG",
				  "destination": "LIS",
				  "departureDate": "%s",
				  "passengers": 1
				}
				""".formatted(departure);
	}

	private String validFlexiblePayload() {
		LocalDate start = LocalDate.now(ZoneOffset.UTC).plusDays(7);
		LocalDate end = start.plusDays(8);
		return """
				{
				  "origin": "PAR",
				  "destination": "LIS",
				  "windowStartDate": "%s",
				  "windowEndDate": "%s",
				  "stayDurationDays": 5,
				  "passengers": 1
				}
				""".formatted(start, end);
	}
}
