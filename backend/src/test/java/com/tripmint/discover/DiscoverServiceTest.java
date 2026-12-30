package com.tripmint.discover;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tripmint.common.ExternalProviderException;
import com.tripmint.multimodal.BookingLink;
import com.tripmint.multimodal.PriceType;
import com.tripmint.multimodal.TransportMode;
import com.tripmint.multimodal.TripCompareMeta;
import com.tripmint.multimodal.TripCompareOptionResponse;
import com.tripmint.multimodal.TripCompareRequest;
import com.tripmint.multimodal.TripCompareResponse;
import com.tripmint.multimodal.TripCompareService;
import com.tripmint.multimodal.TripSortMode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class DiscoverServiceTest {

	private final TripCompareService tripCompareService = mock(TripCompareService.class);
	private final DiscoverService discoverService = new DiscoverService(tripCompareService);

	private final LocalDate departure = LocalDate.of(2027, 6, 10);
	private final LocalDate returnDate = LocalDate.of(2027, 6, 14);

	@Test
	void excludesOriginAndCapsEvaluatedDestinationsAtEight() {
		when(tripCompareService.compare(any())).thenAnswer(invocation -> {
			TripCompareRequest req = invocation.getArgument(0);
			return emptyResponse(req);
		});

		DiscoverRequest request = new DiscoverRequest(
				"lon",
				departure,
				returnDate,
				1,
				new BigDecimal("300.00"),
				List.of(TransportMode.FLIGHT, TransportMode.TRAIN),
				false,
				TripSortMode.CHEAPEST);

		DiscoverResponse response = discoverService.discover(request);

		assertThat(response.origin()).isEqualTo("LON");
		assertThat(response.evaluatedDestinations()).isEqualTo(8);
		assertThat(response.matchedDestinations()).isZero();
		assertThat(response.destinations()).isEmpty();

		ArgumentCaptor<TripCompareRequest> captor = ArgumentCaptor.forClass(TripCompareRequest.class);
		verify(tripCompareService, times(8)).compare(captor.capture());
		assertThat(captor.getAllValues())
				.extracting(TripCompareRequest::destination)
				.doesNotContain("LON")
				.hasSize(8);
	}

	@Test
	void filtersOverBudgetDestinationsAndSortsAccessibleByPriceAscending() {
		when(tripCompareService.compare(any())).thenAnswer(invocation -> {
			TripCompareRequest req = invocation.getArgument(0);
			return switch (req.destination()) {
				case "LIS" -> responseWithOption(req, TransportMode.FLIGHT, "TAP", "189.00", 160, 120.5, 78.0);
				case "LON" -> responseWithOption(req, TransportMode.TRAIN, "Eurostar", "112.50", 140, 4.2, 92.4);
				case "BCN" -> responseWithOption(req, TransportMode.BUS, "FlixBus", "145.00", 620, 28.0, 65.0);
				default -> emptyResponse(req);
			};
		});

		DiscoverRequest request = new DiscoverRequest(
				"PAR",
				departure,
				returnDate,
				1,
				new BigDecimal("250.00"),
				null,
				false,
				TripSortMode.CHEAPEST);

		DiscoverResponse response = discoverService.discover(request);

		assertThat(response.evaluatedDestinations()).isEqualTo(8);
		assertThat(response.matchedDestinations()).isEqualTo(3);
		assertThat(response.currency()).isEqualTo("EUR");
		assertThat(response.destinations())
				.extracting(DiscoverDestinationOption::destinationCode)
				.containsExactly("LON", "BCN", "LIS");
		assertThat(response.destinations().getFirst().bestMode()).isEqualTo(TransportMode.TRAIN);
		assertThat(response.destinations().getFirst().bookingUrl()).isEqualTo("https://example.com/LON");
	}

	@Test
	void toleratesOneFailingDestinationWithoutBreakingRemainingResults() {
		when(tripCompareService.compare(any())).thenAnswer(invocation -> {
			TripCompareRequest req = invocation.getArgument(0);
			if ("MAD".equals(req.destination())) {
				throw new ExternalProviderException("upstream 502");
			}
			if ("AMS".equals(req.destination())) {
				return responseWithOption(req, TransportMode.TRAIN, "Eurostar", "99.00", 205, 6.1, 90.0);
			}
			return emptyResponse(req);
		});

		DiscoverRequest request = new DiscoverRequest(
				"PAR",
				departure,
				returnDate,
				2,
				new BigDecimal("220.00"),
				List.of(TransportMode.FLIGHT, TransportMode.TRAIN, TransportMode.BUS),
				true,
				TripSortMode.CHEAPEST);

		DiscoverResponse response = discoverService.discover(request);

		assertThat(response.evaluatedDestinations()).isEqualTo(8);
		assertThat(response.matchedDestinations()).isEqualTo(1);
		assertThat(response.destinations().getFirst().destinationCode()).isEqualTo("AMS");
		assertThat(response.destinations().getFirst().carrierName()).isEqualTo("Eurostar");
	}

	private TripCompareResponse emptyResponse(TripCompareRequest req) {
		TripCompareMeta meta = new TripCompareMeta(
				req.origin(),
				req.destination(),
				req.departureDate(),
				req.returnDate(),
				4,
				req.passengers(),
				req.maxBudget(),
				req.sortBy(),
				0,
				1,
				List.of(),
				"STUB_DEMO");
		return new TripCompareResponse(meta, List.of());
	}

	private TripCompareResponse responseWithOption(
			TripCompareRequest req,
			TransportMode mode,
			String carrier,
			String totalPrice,
			int durationMinutes,
			double co2Kg,
			double score) {
		BigDecimal price = new BigDecimal(totalPrice);
		TripCompareOptionResponse option = new TripCompareOptionResponse(
				"opt-" + req.destination(),
				mode,
				"stub",
				carrier,
				price,
				null,
				null,
				null,
				price,
				"EUR",
				durationMinutes,
				0,
				score,
				List.of(),
				List.of(new BookingLink("Partner", "Book", "https://example.com/" + req.destination())),
				PriceType.DEMO,
				req.origin(),
				co2Kg,
				durationMinutes);
		TripCompareMeta meta = new TripCompareMeta(
				req.origin(),
				req.destination(),
				req.departureDate(),
				req.returnDate(),
				4,
				req.passengers(),
				req.maxBudget(),
				req.sortBy(),
				1,
				0,
				List.of(),
				"STUB_DEMO");
		return new TripCompareResponse(meta, List.of(option));
	}
}
