package com.tripmint.multimodal.navitia;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * External DTOs confined to the Navitia/SNCF adapter package (never leaked to domain/API contracts).
 */
final class NavitiaDtos {

	private NavitiaDtos() {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record JourneysResponse(List<Journey> journeys) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Journey(
			int duration,
			@JsonProperty("nb_transfers") int nbTransfers,
			@JsonProperty("departure_date_time") String departureDateTime,
			@JsonProperty("arrival_date_time") String arrivalDateTime,
			List<Section> sections) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Section(
			String type,
			int duration,
			@JsonProperty("departure_date_time") String departureDateTime,
			@JsonProperty("arrival_date_time") String arrivalDateTime,
			Place from,
			Place to,
			@JsonProperty("display_informations") DisplayInformations displayInformations) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Place(String name) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record DisplayInformations(
			@JsonProperty("commercial_mode") String commercialMode,
			String label,
			String headsign,
			String network) {
	}
}
