package com.tripmint.multimodal.serpapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.tripmint.multimodal.PriceType;
import com.tripmint.multimodal.StayOption;
import com.tripmint.multimodal.StayTier;
import com.tripmint.multimodal.StayType;
import com.tripmint.multimodal.StubStayProvider;
import com.tripmint.multimodal.TripCompareRequest;
import com.tripmint.multimodal.TripSortMode;
import com.tripmint.multimodal.TransportMode;
import com.tripmint.search.StubAirportProvider;
import com.tripmint.search.serpapi.SerpApiProperties;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SerpApiStayAdapterTest {

	private static final String SAMPLE_RESPONSE = """
			{
			  "search_metadata": {
			    "google_hotels_url": "https://www.google.com/travel/search?q=Hotels+Barcelona"
			  },
			  "properties": [
			    {
			      "name": "Hotel Jazz Barcelona",
			      "type": "hotel",
			      "link": "https://www.hoteljazz.com/",
			      "hotel_class": "3-star hotel",
			      "extracted_hotel_class": 3,
			      "overall_rating": 4.5,
			      "reviews": 2450,
			      "rate_per_night": { "lowest": "142 €", "extracted_lowest": 142 },
			      "total_rate": { "lowest": "710 €", "extracted_lowest": 710 },
			      "nearby_places": [ { "name": "Plaça de Catalunya" } ],
			      "free_cancellation": true
			    },
			    {
			      "name": "Hostal Central BCN",
			      "type": "hotel",
			      "hotel_class": "2-star hotel",
			      "extracted_hotel_class": 2,
			      "overall_rating": 4.1,
			      "reviews": 610,
			      "rate_per_night": { "lowest": "89 €", "extracted_lowest": 89 },
			      "total_rate": { "lowest": "445 €", "extracted_lowest": 445 },
			      "nearby_places": [ { "name": "Passeig de Gràcia" } ]
			    }
			  ]
			}
			""";

	private static TripCompareRequest sampleRequest() {
		return new TripCompareRequest(
				"PAR",
				"BCN",
				LocalDate.of(2027, 1, 11),
				LocalDate.of(2027, 1, 16),
				1,
				List.of(TransportMode.FLIGHT),
				true,
				StayType.HOTEL,
				StayTier.STANDARD,
				null,
				TripSortMode.BALANCED,
				List.of());
	}

	@Test
	void mapsLiveGoogleHotelsAndCachesRepeatedCalls() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://serpapi.test");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		server.expect(requestTo(Matchers.allOf(
						Matchers.containsString("/search.json"),
						Matchers.containsString("engine=google_hotels"),
						Matchers.containsString("Barcelona"),
						Matchers.containsString("check_in_date=2027-01-11"),
						Matchers.containsString("check_out_date=2027-01-16"))))
				.andRespond(withSuccess(SAMPLE_RESPONSE, MediaType.APPLICATION_JSON));

		SerpApiProperties props = new SerpApiProperties(
				"https://serpapi.test", "test-key", Duration.ofSeconds(3), Duration.ofSeconds(10));
		SerpApiStayAdapter adapter = new SerpApiStayAdapter(
				builder.build(), props, new StubStayProvider(), null, new StubAirportProvider());

		List<StayOption> first = adapter.listOptions(sampleRequest(), 5);
		List<StayOption> second = adapter.listOptions(sampleRequest(), 5);

		server.verify();
		assertThat(first).hasSize(2);
		assertThat(second).isEqualTo(first);

		// Sorted by totalPrice ascending: Hostal Central BCN (445) before Hotel Jazz (710)
		StayOption cheapest = first.get(0);
		assertThat(cheapest.propertyName()).isEqualTo("Hostal Central BCN");
		assertThat(cheapest.nightlyPrice()).isEqualByComparingTo(new BigDecimal("89.00"));
		assertThat(cheapest.totalPrice()).isEqualByComparingTo(new BigDecimal("445.00"));
		assertThat(cheapest.rating()).isEqualTo(8.2);
		assertThat(cheapest.reviewCount()).isEqualTo(610);
		assertThat(cheapest.category()).isEqualTo("Hôtel 2*");
		assertThat(cheapest.neighborhood()).isEqualTo("Près de Passeig de Gràcia");
		assertThat(cheapest.bookingUrl()).isEqualTo("https://www.google.com/travel/search?q=Hotels+Barcelona");
		assertThat(cheapest.priceType()).isEqualTo(PriceType.LIVE);

		StayOption secondOpt = first.get(1);
		assertThat(secondOpt.propertyName()).isEqualTo("Hotel Jazz Barcelona");
		assertThat(secondOpt.bookingUrl()).isEqualTo("https://www.hoteljazz.com/");
		assertThat(secondOpt.freeCancellation()).isTrue();
		assertThat(secondOpt.rating()).isEqualTo(9.0);
	}

	@Test
	void fallsBackTransparentlyWhenQuotaExceeded() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://serpapi.test");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
		server.expect(requestTo(Matchers.containsString("engine=google_hotels")))
				.andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

		SerpApiProperties props = new SerpApiProperties(
				"https://serpapi.test", "test-key", Duration.ofSeconds(3), Duration.ofSeconds(10));
		SerpApiStayAdapter adapter = new SerpApiStayAdapter(
				builder.build(), props, new StubStayProvider(), null, new StubAirportProvider());

		List<StayOption> options = adapter.listOptions(sampleRequest(), 5);

		server.verify();
		assertThat(options).isNotEmpty();
		assertThat(options.getFirst().priceType()).isEqualTo(PriceType.DEMO);
	}

	@Test
	void fallsBackWithoutHttpCallWhenApiKeyBlank() {
		RestClient.Builder builder = RestClient.builder().baseUrl("https://serpapi.test");
		MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

		SerpApiProperties props = new SerpApiProperties(
				"https://serpapi.test", "", Duration.ofSeconds(3), Duration.ofSeconds(10));
		SerpApiStayAdapter adapter = new SerpApiStayAdapter(
				builder.build(), props, new StubStayProvider(), null, new StubAirportProvider());

		List<StayOption> options = adapter.listOptions(sampleRequest(), 5);

		server.verify();
		assertThat(options).isNotEmpty();
	}
}
