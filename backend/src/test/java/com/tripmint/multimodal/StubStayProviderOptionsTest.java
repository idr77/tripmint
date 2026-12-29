package com.tripmint.multimodal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class StubStayProviderOptionsTest {

	@Test
	void returnsThreeOrderedStayOptionsWithRatingsAndBookingUrls() {
		StubStayProvider provider = new StubStayProvider();
		TripCompareRequest request = new TripCompareRequest(
				"PAR",
				"LON",
				LocalDate.of(2027, 6, 10),
				LocalDate.of(2027, 6, 13),
				2,
				List.of(TransportMode.FLIGHT),
				true,
				StayType.HOTEL,
				StayTier.STANDARD,
				null,
				TripSortMode.BALANCED);

		List<StayOption> options = provider.listOptions(request, 3);

		assertThat(options).hasSize(3);
		assertThat(options.get(0).totalPrice()).isLessThan(options.get(1).totalPrice());
		assertThat(options.get(1).totalPrice()).isLessThan(options.get(2).totalPrice());
		assertThat(options.get(1).freeCancellation()).isTrue();
		assertThat(options.get(2).rating()).isGreaterThan(9.0);
		assertThat(options).allSatisfy(opt -> {
			assertThat(opt.bookingUrl()).startsWith("https://www.booking.com/searchresults.html");
			assertThat(opt.priceType()).isEqualTo(PriceType.DEMO);
		});
	}
}
