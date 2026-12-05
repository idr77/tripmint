package com.tripmint.controller;

import com.tripmint.model.FlightSearchRequest;
import com.tripmint.model.FlightSearchResponse;
import com.tripmint.service.FlightSearchService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/flights")
public class FlightSearchController {

	private final FlightSearchService flightSearchService;

	public FlightSearchController(FlightSearchService flightSearchService) {
		this.flightSearchService = flightSearchService;
	}

	@PostMapping("/search")
	public ResponseEntity<FlightSearchResponse> search(@Valid @RequestBody FlightSearchRequest request) {
		return ResponseEntity.ok(flightSearchService.search(request));
	}
}
