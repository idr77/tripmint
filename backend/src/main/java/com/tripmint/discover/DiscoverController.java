package com.tripmint.discover;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/discover")
public class DiscoverController {

	private final DiscoverService discoverService;

	public DiscoverController(DiscoverService discoverService) {
		this.discoverService = discoverService;
	}

	@PostMapping
	public DiscoverResponse discover(@Valid @RequestBody DiscoverRequest request) {
		return discoverService.discover(request);
	}
}
