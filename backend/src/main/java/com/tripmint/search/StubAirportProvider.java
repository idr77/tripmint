package com.tripmint.search;

import com.tripmint.search.AirportSuggestion;
import java.util.List;
import java.util.Locale;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

/**
 * Local stub implementation of {@link AirportProvider} for development, tests,
 * and flight providers that do not supply their own airport autocomplete (e.g. Travelpayouts).
 */
@Component
@ConditionalOnExpression("!'duffel'.equalsIgnoreCase('${tripmint.flight-provider.type:stub}')")
public class StubAirportProvider implements AirportProvider {

	private static final List<AirportSuggestion> AIRPORTS = List.of(
			new AirportSuggestion("PAR", "Paris (Tous les aéroports)", "Paris", "FR"),
			new AirportSuggestion("CDG", "Paris Charles de Gaulle", "Paris", "FR"),
			new AirportSuggestion("ORY", "Paris Orly", "Paris", "FR"),
			new AirportSuggestion("LYS", "Lyon-Saint Exupéry", "Lyon", "FR"),
			new AirportSuggestion("NCE", "Nice Côte d'Azur", "Nice", "FR"),
			new AirportSuggestion("MRS", "Marseille Provence", "Marseille", "FR"),
			new AirportSuggestion("LON", "London (All airports)", "London", "GB"),
			new AirportSuggestion("LHR", "London Heathrow", "London", "GB"),
			new AirportSuggestion("LGW", "London Gatwick", "London", "GB"),
			new AirportSuggestion("NYC", "New York (All airports)", "New York", "US"),
			new AirportSuggestion("JFK", "John F. Kennedy International", "New York", "US"),
			new AirportSuggestion("EWR", "Newark Liberty International", "New York", "US"),
			new AirportSuggestion("ROM", "Rome (All airports)", "Rome", "IT"),
			new AirportSuggestion("FCO", "Leonardo da Vinci–Fiumicino", "Rome", "IT"),
			new AirportSuggestion("MIL", "Milan (All airports)", "Milan", "IT"),
			new AirportSuggestion("MXP", "Milan Malpensa", "Milan", "IT"),
			new AirportSuggestion("BCN", "Barcelona–El Prat", "Barcelona", "ES"),
			new AirportSuggestion("MAD", "Adolfo Suárez Madrid–Barajas", "Madrid", "ES"),
			new AirportSuggestion("LIS", "Lisbon Humberto Delgado", "Lisbon", "PT"),
			new AirportSuggestion("AMS", "Amsterdam Schiphol", "Amsterdam", "NL"),
			new AirportSuggestion("FRA", "Frankfurt Airport", "Frankfurt", "DE"),
			new AirportSuggestion("BER", "Berlin Brandenburg", "Berlin", "DE"),
			new AirportSuggestion("DXB", "Dubai International", "Dubai", "AE"),
			new AirportSuggestion("TYO", "Tokyo (All airports)", "Tokyo", "JP"),
			new AirportSuggestion("HND", "Tokyo Haneda", "Tokyo", "JP"),
			new AirportSuggestion("NRT", "Tokyo Narita", "Tokyo", "JP"));

	@Override
	public List<AirportSuggestion> searchAirports(String query) {
		if (query == null || query.isBlank()) {
			return List.of();
		}
		String normalized = query.trim().toLowerCase(Locale.ROOT);
		return AIRPORTS.stream()
				.filter(a -> a.iataCode().toLowerCase(Locale.ROOT).contains(normalized)
						|| a.name().toLowerCase(Locale.ROOT).contains(normalized)
						|| a.cityName().toLowerCase(Locale.ROOT).contains(normalized))
				.limit(10)
				.toList();
	}
}
