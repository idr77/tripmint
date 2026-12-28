package com.tripmint.multimodal.transitous;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * Confined external DTOs for the Transitous (MOTIS 2) /api/v1/plan response.
 */
public final class TransitousDtos {

	private TransitousDtos() {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record PlanResponse(List<Itinerary> itineraries) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Itinerary(
			Long duration,
			String startTime,
			String endTime,
			Integer transfers,
			List<Leg> legs) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Leg(
			String mode,
			String startTime,
			String endTime,
			Long duration,
			Place from,
			Place to,
			String agencyName,
			String routeShortName,
			String tripShortName) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Place(String name) {
	}
}
