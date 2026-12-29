package com.tripmint.multimodal;

import com.tripmint.common.CabinClass;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightProvider;
import com.tripmint.search.FlightSearchRequest;
import com.tripmint.search.FlightSegment;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Adapter/Strategy bridging the existing {@link FlightProvider} into the multimodal pipeline.
 */
@Component
public class FlightTransportProvider implements TransportProvider {

	private final FlightProvider flightProvider;

	public FlightTransportProvider(FlightProvider flightProvider) {
		this.flightProvider = flightProvider;
	}

	@Override
	public TransportMode mode() {
		return TransportMode.FLIGHT;
	}

	@Override
	public String providerName() {
		return flightProvider.providerName();
	}

	@Override
	public List<TransportOption> search(TripCompareRequest request) {
		FlightSearchRequest flightRequest = new FlightSearchRequest(
				request.origin(),
				request.destination(),
				request.departureDate(),
				request.returnDate(),
				request.passengers(),
				null,
				CabinClass.ECONOMY,
				null);
		return flightProvider.searchFlights(flightRequest).stream()
				.map(this::toTransportOption)
				.toList();
	}

	private TransportOption toTransportOption(FlightOffer offer) {
		String carrier = offer.airlineName() != null && !offer.airlineName().isBlank()
				? offer.airlineName()
				: "Compagnie aérienne";
		List<TransportSegment> segments = offer.slices().stream()
				.flatMap(slice -> slice.segments().stream())
				.map(this::toSegment)
				.toList();
		String effectiveProvider = offer.provider() != null && !offer.provider().isBlank()
				? offer.provider()
				: flightProvider.providerName();
		PriceType priceType = resolvePriceType(effectiveProvider);
		return new FlightTransportOption(
				"flight-" + offer.id(),
				effectiveProvider,
				carrier,
				offer.totalAmount(),
				offer.currency(),
				offer.totalDurationMinutes(),
				offer.maxStopsAcrossSlices(),
				segments,
				priceType,
				offer.bookingUrl());
	}

	private PriceType resolvePriceType(String provider) {
		String normalized = provider == null ? "" : provider.toLowerCase();
		if (normalized.contains("serpapi") || normalized.contains("travelpayouts")) {
			return PriceType.LIVE;
		}
		if (normalized.contains("duffel")) {
			return PriceType.SANDBOX;
		}
		return PriceType.DEMO;
	}

	private TransportSegment toSegment(FlightSegment segment) {
		String carrier = segment.marketingCarrierName() != null ? segment.marketingCarrierName() : "";
		String number = segment.flightNumber() != null ? segment.flightNumber() : "";
		return new TransportSegment(
				segment.origin(),
				segment.destination(),
				segment.departureAt() != null ? segment.departureAt().toString() : "",
				segment.arrivalAt() != null ? segment.arrivalAt().toString() : "",
				segment.durationMinutes(),
				carrier,
				number);
	}
}
