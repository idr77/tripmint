package com.tripmint.controller;

import com.tripmint.model.AirportSuggestion;
import com.tripmint.service.AirportService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing airport autocomplete suggestions.
 */
@RestController
@RequestMapping("/api/v1/airports")
public class AirportController {

	private final AirportService airportService;

	public AirportController(AirportService airportService) {
		this.airportService = airportService;
	}

	@GetMapping
	public List<AirportSuggestion> searchAirports(@RequestParam(name = "q", defaultValue = "") String query) {
		return airportService.searchAirports(query);
	}
}
