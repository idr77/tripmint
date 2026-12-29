package com.tripmint.multimodal.serpapi;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

/**
 * Confined DTOs for SerpAPI Google Hotels JSON responses (US-T42).
 * Never leaked outside {@code com.tripmint.multimodal.serpapi}.
 */
final class SerpApiHotelsDtos {

	private SerpApiHotelsDtos() {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record HotelsResponse(
			@JsonProperty("search_metadata") SearchMetadata searchMetadata,
			List<HotelProperty> properties,
			String error) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record SearchMetadata(
			@JsonProperty("google_hotels_url") String googleHotelsUrl) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record HotelProperty(
			String name,
			String type,
			String link,
			@JsonProperty("hotel_class") String hotelClass,
			@JsonProperty("extracted_hotel_class") Integer extractedHotelClass,
			@JsonProperty("overall_rating") Double overallRating,
			Integer reviews,
			@JsonProperty("rate_per_night") Rate ratePerNight,
			@JsonProperty("total_rate") Rate totalRate,
			@JsonProperty("nearby_places") List<NearbyPlace> nearbyPlaces,
			List<String> amenities,
			@JsonProperty("free_cancellation") Boolean freeCancellation) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Rate(
			String lowest,
			@JsonProperty("extracted_lowest") BigDecimal extractedLowest,
			@JsonProperty("before_taxes_fees") String beforeTaxesFees,
			@JsonProperty("extracted_before_taxes_fees") BigDecimal extractedBeforeTaxesFees) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record NearbyPlace(String name) {
	}
}
