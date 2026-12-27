package com.tripmint.controller;

import com.tripmint.model.CabinClass;
import com.tripmint.model.PriceTrendResponse;
import com.tripmint.service.PriceSnapshotService;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/pricing")
public class PricingController {

	private final PriceSnapshotService priceSnapshotService;

	public PricingController(PriceSnapshotService priceSnapshotService) {
		this.priceSnapshotService = priceSnapshotService;
	}

	@GetMapping("/trends")
	public ResponseEntity<PriceTrendResponse> getTrends(
			@RequestParam @Pattern(regexp = "^[A-Za-z]{3}$", message = "origin must be a 3-letter IATA code") String origin,
			@RequestParam @Pattern(regexp = "^[A-Za-z]{3}$", message = "destination must be a 3-letter IATA code") String destination,
			@RequestParam(defaultValue = "ECONOMY") CabinClass cabinClass,
			@RequestParam(required = false) @DecimalMin(value = "0.01", message = "currentPrice must be strictly positive") BigDecimal currentPrice,
			@RequestParam(defaultValue = "30") @Min(7) @Max(90) int windowDays) {
		return ResponseEntity.ok(
				priceSnapshotService.getPriceTrend(origin, destination, cabinClass, currentPrice, windowDays));
	}
}
