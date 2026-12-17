package com.tripmint.pricing;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.tripmint.common.AppConfig;
import com.tripmint.common.GlobalExceptionHandler;
import com.tripmint.common.CabinClass;
import com.tripmint.pricing.PriceTrendPoint;
import com.tripmint.pricing.PriceTrendResponse;
import com.tripmint.pricing.PriceVerdict;
import com.tripmint.pricing.PriceSnapshotService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PricingController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({AppConfig.class, GlobalExceptionHandler.class})
class PricingControllerWebMvcTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private PriceSnapshotService priceSnapshotService;

	@Test
	void returnsTrendPayloadOnValidQuery() throws Exception {
		PriceTrendResponse trend = new PriceTrendResponse(
				"PAR",
				"LIS",
				CabinClass.ECONOMY,
				"EUR",
				30,
				5,
				new BigDecimal("180.00"),
				new BigDecimal("150.00"),
				new BigDecimal("210.00"),
				new BigDecimal("172.50"),
				new BigDecimal("152.00"),
				new BigDecimal("-28.00"),
				new BigDecimal("-15.6"),
				PriceVerdict.GOOD_DEAL,
				List.of(new PriceTrendPoint(
						LocalDate.of(2026, 12, 9),
						new BigDecimal("160.00"),
						new BigDecimal("172.50"),
						new BigDecimal("-10.00"))));

		when(priceSnapshotService.getPriceTrend(
				eq("PAR"),
				eq("LIS"),
				eq(CabinClass.ECONOMY),
				eq(new BigDecimal("152.00")),
				eq(30)))
				.thenReturn(trend);

		mockMvc.perform(get("/api/v1/pricing/trends")
						.param("origin", "PAR")
						.param("destination", "LIS")
						.param("currentPrice", "152.00"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.origin").value("PAR"))
				.andExpect(jsonPath("$.destination").value("LIS"))
				.andExpect(jsonPath("$.sampleCount").value(5))
				.andExpect(jsonPath("$.avgPrice").value(180.0))
				.andExpect(jsonPath("$.deltaPercent").value(-15.6))
				.andExpect(jsonPath("$.verdict").value("GOOD_DEAL"))
				.andExpect(jsonPath("$.points[0].minPrice").value(160.0));
	}

	@Test
	void returns400WhenIataCodeIsInvalid() throws Exception {
		mockMvc.perform(get("/api/v1/pricing/trends")
						.param("origin", "PARIS")
						.param("destination", "LIS"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors.origin").exists());
	}

	@Test
	void returns400WhenRequiredOriginIsMissing() throws Exception {
		mockMvc.perform(get("/api/v1/pricing/trends")
						.param("destination", "LIS"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.fieldErrors.origin").exists());
	}

	@Test
	void returns400WhenOriginEqualsDestination() throws Exception {
		when(priceSnapshotService.getPriceTrend(any(), any(), any(), any(), eq(30)))
				.thenThrow(new IllegalArgumentException("Destination must be different from origin"));

		mockMvc.perform(get("/api/v1/pricing/trends")
						.param("origin", "PAR")
						.param("destination", "PAR"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.message").value("Destination must be different from origin"));
	}
}
