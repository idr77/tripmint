package com.tripmint.search;

import com.tripmint.common.ProviderTimeoutException;
import com.tripmint.common.CabinClass;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.FlightSegment;
import com.tripmint.search.FlightSlice;
import com.tripmint.search.SliceDirection;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component("rawFlightProvider")
@ConditionalOnProperty(
		name = "tripmint.flight-provider.type",
		havingValue = "stub",
		matchIfMissing = true)
public class StubFlightProvider implements FlightProvider {

	private static final String PROVIDER_NAME = "stub";
	private static final Map<String, List<String>> CITY_AIRPORTS = Map.of(
			"PAR", List.of("ORY", "CDG"),
			"LON", List.of("LGW", "LHR"),
			"MIL", List.of("MXP", "LIN"),
			"ROM", List.of("FCO", "CIA"),
			"NYC", List.of("EWR", "JFK"));

	private final Clock clock;

	public StubFlightProvider(Clock clock) {
		this.clock = clock;
	}

	@Override
	public String providerName() {
		return PROVIDER_NAME;
	}

	@Override
	public List<FlightOffer> searchFlights(FlightSearchRequest request) {
		if ("PVD".equals(request.origin()) && "RAI".equals(request.destination())) {
			return List.of();
		}
		if ("STN".equals(request.origin()) && "LHR".equals(request.destination())) {
			throw new ProviderTimeoutException("Simulated timeout on sandbox route STN -> LHR");
		}

		boolean roundTrip = request.returnDate() != null;
		BigDecimal multiplier = BigDecimal.valueOf(request.passengers())
				.multiply(cabinMultiplier(request.cabinClass()))
				.multiply(dayOfWeekMultiplier(request.departureDate().getDayOfWeek()))
				.multiply(roundTrip ? BigDecimal.valueOf(1.75) : BigDecimal.ONE);
		Instant expiresAt = clock.instant().plus(Duration.ofMinutes(30));

		List<FlightOffer> offers = new ArrayList<>();
		offers.add(buildDirectOffer(
				"stub_off_01", "TM", "TripMint Air", "TM104",
				price(new BigDecimal("89.50"), multiplier),
				resolveAirport(request.origin(), 0),
				resolveAirport(request.destination(), 0),
				request, LocalTime.of(7, 15), 145, expiresAt));
		offers.add(buildOneStopOffer(
				"stub_off_02", "EJ", "EuroJet Connect", "EJ221", "EJ418", "MAD",
				price(new BigDecimal("112.00"), multiplier),
				resolveAirport(request.origin(), 1),
				resolveAirport(request.destination(), 1),
				request, LocalTime.of(9, 40), 105, 65, 95, expiresAt));
		offers.add(buildDirectOffer(
				"stub_off_03", "AF", "Air Horizon", "AF812",
				price(new BigDecimal("142.50"), multiplier),
				resolveAirport(request.origin(), 1),
				resolveAirport(request.destination(), 0),
				request, LocalTime.of(13, 20), 135, expiresAt));
		offers.add(buildDirectOffer(
				"stub_off_04", "TP", "Atlantic Wings", "TP439",
				price(new BigDecimal("215.00"), multiplier),
				resolveAirport(request.origin(), 0),
				resolveAirport(request.destination(), 1),
				request, LocalTime.of(18, 5), 130, expiresAt));

		return List.copyOf(offers);
	}

	private FlightOffer buildDirectOffer(
			String id,
			String airlineCode,
			String airlineName,
			String flightNumber,
			BigDecimal totalAmount,
			String resolvedOrigin,
			String resolvedDestination,
			FlightSearchRequest request,
			LocalTime departureTime,
			int durationMinutes,
			Instant expiresAt) {
		List<FlightSlice> slices = new ArrayList<>();
		slices.add(directSlice(
				SliceDirection.OUTBOUND,
				resolvedOrigin,
				resolvedDestination,
				request.departureDate(),
				departureTime,
				durationMinutes,
				airlineCode,
				airlineName,
				flightNumber));

		if (request.returnDate() != null) {
			slices.add(directSlice(
					SliceDirection.INBOUND,
					resolvedDestination,
					resolvedOrigin,
					request.returnDate(),
					departureTime.plusHours(3),
					durationMinutes + 10,
					airlineCode,
					airlineName,
					flightNumber + "R"));
		}

		return new FlightOffer(
				id,
				PROVIDER_NAME,
				totalAmount,
				"EUR",
				airlineCode,
				airlineName,
				expiresAt,
				List.copyOf(slices));
	}

	private FlightOffer buildOneStopOffer(
			String id,
			String airlineCode,
			String airlineName,
			String firstFlightNumber,
			String secondFlightNumber,
			String layoverAirport,
			BigDecimal totalAmount,
			String resolvedOrigin,
			String resolvedDestination,
			FlightSearchRequest request,
			LocalTime departureTime,
			int firstLegMinutes,
			int layoverMinutes,
			int secondLegMinutes,
			Instant expiresAt) {
		String hub = resolveLayoverHub(resolvedOrigin, resolvedDestination, layoverAirport);
		List<FlightSlice> slices = new ArrayList<>();
		slices.add(oneStopSlice(
				SliceDirection.OUTBOUND,
				resolvedOrigin,
				resolvedDestination,
				hub,
				request.departureDate(),
				departureTime,
				firstLegMinutes,
				layoverMinutes,
				secondLegMinutes,
				airlineCode,
				airlineName,
				firstFlightNumber,
				secondFlightNumber));

		if (request.returnDate() != null) {
			slices.add(oneStopSlice(
					SliceDirection.INBOUND,
					resolvedDestination,
					resolvedOrigin,
					hub,
					request.returnDate(),
					departureTime.plusHours(2),
					secondLegMinutes,
					layoverMinutes,
					firstLegMinutes,
					airlineCode,
					airlineName,
					secondFlightNumber + "R",
					firstFlightNumber + "R"));
		}

		return new FlightOffer(
				id,
				PROVIDER_NAME,
				totalAmount,
				"EUR",
				airlineCode,
				airlineName,
				expiresAt,
				List.copyOf(slices));
	}

	private FlightSlice directSlice(
			SliceDirection direction,
			String origin,
			String destination,
			LocalDate date,
			LocalTime departureTime,
			int durationMinutes,
			String carrierCode,
			String carrierName,
			String flightNumber) {
		LocalDateTime departure = LocalDateTime.of(date, departureTime);
		LocalDateTime arrival = departure.plusMinutes(durationMinutes);
		FlightSegment segment = new FlightSegment(
				origin,
				destination,
				departure,
				arrival,
				durationMinutes,
				carrierCode,
				carrierName,
				carrierName,
				flightNumber);
		return new FlightSlice(
				direction,
				origin,
				destination,
				departure,
				arrival,
				durationMinutes,
				0,
				List.of(segment));
	}

	private FlightSlice oneStopSlice(
			SliceDirection direction,
			String origin,
			String destination,
			String hub,
			LocalDate date,
			LocalTime departureTime,
			int firstLegMinutes,
			int layoverMinutes,
			int secondLegMinutes,
			String carrierCode,
			String carrierName,
			String firstFlightNumber,
			String secondFlightNumber) {
		LocalDateTime dep1 = LocalDateTime.of(date, departureTime);
		LocalDateTime arr1 = dep1.plusMinutes(firstLegMinutes);
		LocalDateTime dep2 = arr1.plusMinutes(layoverMinutes);
		LocalDateTime arr2 = dep2.plusMinutes(secondLegMinutes);
		int totalDuration = firstLegMinutes + layoverMinutes + secondLegMinutes;

		FlightSegment first = new FlightSegment(
				origin, hub, dep1, arr1, firstLegMinutes,
				carrierCode, carrierName, carrierName, firstFlightNumber);
		FlightSegment second = new FlightSegment(
				hub, destination, dep2, arr2, secondLegMinutes,
				carrierCode, carrierName, carrierName + " Regional", secondFlightNumber);

		return new FlightSlice(
				direction,
				origin,
				destination,
				dep1,
				arr2,
				totalDuration,
				1,
				List.of(first, second));
	}

	private static String resolveLayoverHub(String origin, String destination, String preferredHub) {
		if (!preferredHub.equals(origin) && !preferredHub.equals(destination)) {
			return preferredHub;
		}
		return !"AMS".equals(origin) && !"AMS".equals(destination) ? "AMS" : "FRA";
	}

	private static String resolveAirport(String iataCode, int offerIndex) {
		List<String> airports = CITY_AIRPORTS.get(iataCode);
		if (airports == null || airports.isEmpty()) {
			return iataCode;
		}
		return airports.get(offerIndex % airports.size());
	}

	private static BigDecimal dayOfWeekMultiplier(DayOfWeek dayOfWeek) {
		return switch (dayOfWeek) {
			case TUESDAY -> new BigDecimal("0.90");
			case WEDNESDAY -> new BigDecimal("0.92");
			case MONDAY -> BigDecimal.ONE;
			case THURSDAY -> new BigDecimal("1.04");
			case SATURDAY -> new BigDecimal("1.10");
			case FRIDAY -> new BigDecimal("1.15");
			case SUNDAY -> new BigDecimal("1.18");
		};
	}

	private static BigDecimal cabinMultiplier(CabinClass cabinClass) {
		return switch (cabinClass) {
			case ECONOMY -> BigDecimal.ONE;
			case PREMIUM_ECONOMY -> new BigDecimal("1.45");
			case BUSINESS -> new BigDecimal("2.30");
			case FIRST -> new BigDecimal("3.50");
		};
	}

	private static BigDecimal price(BigDecimal base, BigDecimal multiplier) {
		return base.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
	}
}
