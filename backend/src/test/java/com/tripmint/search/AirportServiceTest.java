package com.tripmint.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.tripmint.search.AirportProvider;
import com.tripmint.search.AirportSuggestion;
import java.util.List;
import org.junit.jupiter.api.Test;

class AirportServiceTest {

	private final AirportProvider airportProvider = mock(AirportProvider.class);
	private final AirportService airportService = new AirportService(airportProvider);

	@Test
	void returnsEmptyListWhenQueryIsTooShort() {
		assertThat(airportService.searchAirports(null)).isEmpty();
		assertThat(airportService.searchAirports("")).isEmpty();
		assertThat(airportService.searchAirports(" p ")).isEmpty();
		verifyNoInteractions(airportProvider);
	}

	@Test
	void delegatesTrimmedQueryToProvider() {
		List<AirportSuggestion> expected = List.of(
				new AirportSuggestion("CDG", "Paris Charles de Gaulle", "Paris", "FR"));
		when(airportProvider.searchAirports("par")).thenReturn(expected);

		List<AirportSuggestion> result = airportService.searchAirports("  par  ");

		assertThat(result).isEqualTo(expected);
		verify(airportProvider).searchAirports("par");
	}
}
