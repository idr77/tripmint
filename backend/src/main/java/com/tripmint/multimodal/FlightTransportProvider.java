package com.tripmint.multimodal;

import com.tripmint.common.CabinClass;
import com.tripmint.search.FlightOffer;
import com.tripmint.search.FlightProvider;
import com.tripmint.search.FlightSearchRequest;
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
		return new FlightTransportOption(
				"flight-" + offer.id(),
				flightProvider.providerName(),
				carrier,
				offer.totalAmount(),
				offer.currency(),
				offer.totalDurationMinutes(),
				offer.maxStopsAcrossSlices());
	}
}
