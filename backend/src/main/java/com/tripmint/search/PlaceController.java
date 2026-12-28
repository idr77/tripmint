package com.tripmint.search;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing unified place autocomplete suggestions (cities, airports, stations).
 */
@RestController
@RequestMapping("/api/v1/places")
public class PlaceController {

	private final PlaceService placeService;

	public PlaceController(PlaceService placeService) {
		this.placeService = placeService;
	}

	@GetMapping
	public List<PlaceSuggestion> searchPlaces(@RequestParam(name = "q", defaultValue = "") String query) {
		return placeService.searchPlaces(query);
	}
}
