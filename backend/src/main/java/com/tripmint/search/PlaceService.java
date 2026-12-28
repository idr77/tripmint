package com.tripmint.search;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Merges airport/city suggestions from {@link AirportProvider} with major European train/bus hubs
 * so the unified search form supports both IATA codes and station names (US-T33).
 */
@Service
public class PlaceService {

	private static final List<PlaceSuggestion> STATION_HUBS = List.of(
			new PlaceSuggestion("PAR", "Paris (Tous : aéroports, gares & bus)", "Paris", "FR", PlaceType.CITY),
			new PlaceSuggestion("PAR", "Paris Gare de Lyon", "Paris", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("PAR", "Paris Gare du Nord", "Paris", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("PAR", "Paris Montparnasse", "Paris", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("PAR", "Paris Gare de l'Est", "Paris", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("PAR", "Paris Gare d'Austerlitz", "Paris", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("PAR", "Paris Bercy Seine (Bus)", "Paris", "FR", PlaceType.BUS_STATION),
			new PlaceSuggestion("LYS", "Lyon Part-Dieu", "Lyon", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("GVA", "Genève Cornavin", "Genève", "CH", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("GVA", "Genève Aéroport", "Genève", "CH", PlaceType.AIRPORT),
			new PlaceSuggestion("MRS", "Marseille Saint-Charles", "Marseille", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("BOD", "Bordeaux Saint-Jean", "Bordeaux", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("NCE", "Nice-Ville", "Nice", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("TLS", "Toulouse Matabiau", "Toulouse", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("LIL", "Lille Europe", "Lille", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("NTE", "Nantes", "Nantes", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("RNS", "Rennes", "Rennes", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("SXB", "Strasbourg", "Strasbourg", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("MPL", "Montpellier Saint-Roch", "Montpellier", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("LDE", "Tarbes", "Tarbes", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("LDE", "Lourdes", "Lourdes", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("LDE", "Tarbes-Lourdes-Pyrénées (Aéroport)", "Tarbes", "FR", PlaceType.AIRPORT),
			new PlaceSuggestion("BIQ", "Biarritz", "Biarritz", "FR", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("BRU", "Bruxelles-Midi", "Bruxelles", "BE", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("LON", "London (All: airports, rail & coach)", "London", "GB", PlaceType.CITY),
			new PlaceSuggestion("LON", "London St Pancras International", "London", "GB", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("LON", "London Victoria Coach Station", "London", "GB", PlaceType.BUS_STATION),
			new PlaceSuggestion("AMS", "Amsterdam Centraal", "Amsterdam", "NL", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("BCN", "Barcelona Sants", "Barcelona", "ES", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("MAD", "Madrid Atocha", "Madrid", "ES", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("MIL", "Milano Centrale", "Milan", "IT", PlaceType.TRAIN_STATION),
			new PlaceSuggestion("ROM", "Roma Termini", "Rome", "IT", PlaceType.TRAIN_STATION));

	private final AirportProvider airportProvider;

	public PlaceService(AirportProvider airportProvider) {
		this.airportProvider = airportProvider;
	}

	public List<PlaceSuggestion> searchPlaces(String query) {
		if (query == null || query.trim().length() < 2) {
			return List.of();
		}
		String normalized = query.trim().toLowerCase(Locale.ROOT);
		Map<String, PlaceSuggestion> deduped = new LinkedHashMap<>();

		for (PlaceSuggestion hub : STATION_HUBS) {
			if (matches(hub, normalized)) {
				deduped.putIfAbsent(hub.type() + ":" + hub.code() + ":" + hub.name(), hub);
			}
		}

		for (AirportSuggestion airport : airportProvider.searchAirports(query)) {
			PlaceType type = airport.name() != null
					&& (airport.name().toLowerCase(Locale.ROOT).contains("tous")
							|| airport.name().toLowerCase(Locale.ROOT).contains("all airports"))
					? PlaceType.CITY
					: PlaceType.AIRPORT;
			PlaceSuggestion suggestion = new PlaceSuggestion(
					airport.iataCode(),
					airport.name(),
					airport.cityName(),
					airport.countryCode(),
					type);
			deduped.putIfAbsent(suggestion.type() + ":" + suggestion.code() + ":" + suggestion.name(), suggestion);
		}

		// Dynamically synthesize a universal CITY option for every city present in results
		// that does not already have a PlaceType.CITY entry (no hardcoded city list!).
		Map<String, PlaceSuggestion> withCities = new LinkedHashMap<>();
		for (PlaceSuggestion suggestion : deduped.values()) {
			if (suggestion.type() == PlaceType.CITY) {
				withCities.putIfAbsent("CITY:" + suggestion.code(), suggestion);
			}
		}
		for (PlaceSuggestion suggestion : deduped.values()) {
			String cityKey = "CITY:" + suggestion.code();
			if (!withCities.containsKey(cityKey)
					&& suggestion.cityName() != null
					&& !suggestion.cityName().isBlank()) {
				withCities.put(cityKey, new PlaceSuggestion(
						suggestion.code(),
						suggestion.cityName() + " (Tous : aéroports, gares & bus)",
						suggestion.cityName(),
						suggestion.countryCode(),
						PlaceType.CITY));
			}
		}
		for (Map.Entry<String, PlaceSuggestion> entry : deduped.entrySet()) {
			if (entry.getValue().type() != PlaceType.CITY) {
				withCities.putIfAbsent(entry.getKey(), entry.getValue());
			}
		}

		return withCities.values().stream().limit(12).toList();
	}

	private boolean matches(PlaceSuggestion place, String normalizedQuery) {
		return place.code().toLowerCase(Locale.ROOT).contains(normalizedQuery)
				|| place.name().toLowerCase(Locale.ROOT).contains(normalizedQuery)
				|| place.cityName().toLowerCase(Locale.ROOT).contains(normalizedQuery);
	}
}
