package com.tripmint.multimodal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class TripCompareIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void comparesFlightsAndTrainsPubliclyWithStayAndScore() throws Exception {
		LocalDate dep = LocalDate.now().plusDays(30);
		LocalDate ret = dep.plusDays(4);
		String payload = """
				{
				  "origin": "PAR",
				  "destination": "LON",
				  "departureDate": "%s",
				  "returnDate": "%s",
				  "passengers": 1,
				  "includeModes": ["FLIGHT", "TRAIN"],
				  "includeStay": true,
				  "sortBy": "BALANCED"
				}
				""".formatted(dep, ret);

		mockMvc.perform(post("/api/v1/trips/compare")
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.meta.origin").value("PAR"))
				.andExpect(jsonPath("$.meta.destination").value("LON"))
				.andExpect(jsonPath("$.meta.nights").value(4))
				.andExpect(jsonPath("$.meta.totalResults").isNumber())
				.andExpect(jsonPath("$.options[0].score").isNumber())
				.andExpect(jsonPath("$.options[0].stayPrice").value(380.0));
	}

	@Test
	void rejectsInvalidRequestWith400() throws Exception {
		mockMvc.perform(post("/api/v1/trips/compare")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "origin": "PAR",
								  "destination": "PAR",
								  "departureDate": "2027-05-10",
								  "passengers": 1
								}
								"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400));
	}
}
