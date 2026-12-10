package com.tripmint.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmint.model.CabinClass;
import com.tripmint.model.PriceSnapshot;
import com.tripmint.model.SnapshotSource;
import com.tripmint.repository.PriceSnapshotRepository;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class PricingIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PriceSnapshotRepository priceSnapshotRepository;

	@BeforeEach
	void cleanSnapshots() {
		priceSnapshotRepository.deleteAll();
	}

	@Test
	void computesWindowFunctionsStatsAndVerdictAcrossMultipleDaysIgnoringExpiredSnapshots() throws Exception {
		Instant now = Instant.now();
		LocalDate tripDate = LocalDate.now(ZoneOffset.UTC).plusDays(20);

		// Outside 30-day window -> must be excluded by SQL WHERE recorded_at >= :since
		priceSnapshotRepository.save(new PriceSnapshot(
				"PAR", "LIS", tripDate, tripDate.plusDays(5), CabinClass.ECONOMY,
				new BigDecimal("500.00"), "EUR", "stub", SnapshotSource.SCHEDULED,
				now.minus(Duration.ofDays(45))));

		// Day -4: two snapshots on the same day -> daily MIN must keep 200.00
		priceSnapshotRepository.save(new PriceSnapshot(
				"PAR", "LIS", tripDate, tripDate.plusDays(5), CabinClass.ECONOMY,
				new BigDecimal("240.00"), "EUR", "stub", SnapshotSource.SEARCH,
				now.minus(Duration.ofDays(4))));
		priceSnapshotRepository.save(new PriceSnapshot(
				"PAR", "LIS", tripDate, tripDate.plusDays(5), CabinClass.ECONOMY,
				new BigDecimal("200.00"), "EUR", "stub", SnapshotSource.SEARCH,
				now.minus(Duration.ofDays(4))));

		// Day -3: 180.00 (delta vs prev = -20.00)
		priceSnapshotRepository.save(new PriceSnapshot(
				"PAR", "LIS", tripDate, tripDate.plusDays(5), CabinClass.ECONOMY,
				new BigDecimal("180.00"), "EUR", "stub", SnapshotSource.SCHEDULED,
				now.minus(Duration.ofDays(3))));

		// Day -2: 190.00 (delta vs prev = +10.00)
		priceSnapshotRepository.save(new PriceSnapshot(
				"PAR", "LIS", tripDate, tripDate.plusDays(5), CabinClass.ECONOMY,
				new BigDecimal("190.00"), "EUR", "stub", SnapshotSource.SEARCH,
				now.minus(Duration.ofDays(2))));

		// Day -1: 230.00 (delta vs prev = +40.00) -> 4-day avg = (200+180+190+230)/4 = 200.00
		priceSnapshotRepository.save(new PriceSnapshot(
				"PAR", "LIS", tripDate, tripDate.plusDays(5), CabinClass.ECONOMY,
				new BigDecimal("230.00"), "EUR", "stub", SnapshotSource.SEARCH,
				now.minus(Duration.ofDays(1))));

		mockMvc.perform(get("/api/v1/pricing/trends")
						.param("origin", "par")
						.param("destination", "lis")
						.param("cabinClass", "ECONOMY")
						.param("currentPrice", "170.00")
						.param("windowDays", "30"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.origin").value("PAR"))
				.andExpect(jsonPath("$.destination").value("LIS"))
				.andExpect(jsonPath("$.sampleCount").value(4))
				.andExpect(jsonPath("$.avgPrice").value(200.0))
				.andExpect(jsonPath("$.minPrice").value(180.0))
				.andExpect(jsonPath("$.maxPrice").value(230.0))
				.andExpect(jsonPath("$.rollingAvg7d").value(200.0))
				.andExpect(jsonPath("$.deltaFromAvg").value(-30.0))
				.andExpect(jsonPath("$.deltaPercent").value(-15.0))
				.andExpect(jsonPath("$.verdict").value("GOOD_DEAL"))
				.andExpect(jsonPath("$.points.length()").value(4))
				.andExpect(jsonPath("$.points[0].minPrice").value(200.0))
				.andExpect(jsonPath("$.points[1].deltaFromPrevious").value(-20.0))
				.andExpect(jsonPath("$.points[2].deltaFromPrevious").value(10.0))
				.andExpect(jsonPath("$.points[3].deltaFromPrevious").value(40.0));
	}

	@Test
	void fixedAndFlexibleSearchesPassivelyRecordPriceSnapshots() throws Exception {
		LocalDate monday = LocalDate.now(ZoneOffset.UTC)
				.plusDays(14)
				.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));

		mockMvc.perform(post("/api/v1/flights/search")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "origin": "PAR",
								  "destination": "LIS",
								  "departureDate": "%s",
								  "returnDate": "%s",
								  "passengers": 1,
								  "cabinClass": "ECONOMY"
								}
								""".formatted(monday, monday.plusDays(4))))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/v1/flights/search/flexible")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "origin": "PAR",
								  "destination": "LIS",
								  "windowStartDate": "%s",
								  "windowEndDate": "%s",
								  "stayDurationDays": 4,
								  "passengers": 1,
								  "cabinClass": "ECONOMY"
								}
								""".formatted(monday, monday.plusDays(6))))
				.andExpect(status().isOk());

		assertThat(priceSnapshotRepository.findAll())
				.hasSize(2)
				.allSatisfy(snapshot -> {
					assertThat(snapshot.getOrigin()).isEqualTo("PAR");
					assertThat(snapshot.getDestination()).isEqualTo("LIS");
					assertThat(snapshot.getSource()).isEqualTo(SnapshotSource.SEARCH);
					assertThat(snapshot.getPrice()).isPositive();
				});
	}
}
