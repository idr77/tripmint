package com.tripmint.multimodal;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/trips")
public class TripCompareController {

	private final TripCompareService tripCompareService;

	public TripCompareController(TripCompareService tripCompareService) {
		this.tripCompareService = tripCompareService;
	}

	@PostMapping("/compare")
	public TripCompareResponse compare(@Valid @RequestBody TripCompareRequest request) {
		return tripCompareService.compare(request);
	}
}
