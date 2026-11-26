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
import com.tripmint.service.FlightSearchService;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(FlightSearchController.class)
@Import({AppConfig.class, GlobalExceptionHandler.class})
class FlightSearchControllerWebMvcTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private FlightSearchService flightSearchService;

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
}
