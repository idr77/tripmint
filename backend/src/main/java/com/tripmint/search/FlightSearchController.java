package com.tripmint.search;

import com.tripmint.search.FlexibleFlightSearchRequest;
import com.tripmint.search.FlexibleFlightSearchResponse;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.FlightSearchResponse;
import com.tripmint.search.FlexibleFlightSearchService;
import com.tripmint.search.FlightSearchService;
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
	private final FlexibleFlightSearchService flexibleFlightSearchService;

	public FlightSearchController(
			FlightSearchService flightSearchService,
			FlexibleFlightSearchService flexibleFlightSearchService) {
		this.flightSearchService = flightSearchService;
		this.flexibleFlightSearchService = flexibleFlightSearchService;
	}

	@PostMapping("/search")
	public ResponseEntity<FlightSearchResponse> search(@Valid @RequestBody FlightSearchRequest request) {
		return ResponseEntity.ok(flightSearchService.search(request));
	}

	@PostMapping("/search/flexible")
	public ResponseEntity<FlexibleFlightSearchResponse> searchFlexible(
			@Valid @RequestBody FlexibleFlightSearchRequest request) {
		return ResponseEntity.ok(flexibleFlightSearchService.searchFlexible(request));
	}
}
