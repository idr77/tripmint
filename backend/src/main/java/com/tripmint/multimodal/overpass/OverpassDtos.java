package com.tripmint.multimodal.overpass;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import java.util.Map;

/**
 * Confined external DTOs for OpenStreetMap Overpass API responses.
 */
public final class OverpassDtos {

	private OverpassDtos() {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record OverpassResponse(List<Element> elements) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Element(
			String type,
			long id,
			Double lat,
			Double lon,
			Map<String, String> tags) {
	}
}
