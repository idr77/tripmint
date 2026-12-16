package com.tripmint.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmint.model.AirportSuggestion;
import com.tripmint.service.AirportService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AirportControllerTest {

	private final AirportService airportService = mock(AirportService.class);
	private final MockMvc mockMvc = MockMvcBuilders
			.standaloneSetup(new AirportController(airportService))
			.build();

	@Test
	void returnsAirportSuggestions() throws Exception {
		when(airportService.searchAirports("par")).thenReturn(List.of(
				new AirportSuggestion("PAR", "Paris (Tous les aéroports)", "Paris", "FR")));

		mockMvc.perform(get("/api/v1/airports").param("q", "par"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].iataCode").value("PAR"))
				.andExpect(jsonPath("$[0].cityName").value("Paris"));
	}
}
