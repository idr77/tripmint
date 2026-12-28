package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Deterministic stub bus provider proving Strategy/OCP extensibility (US-F21 / US-T28).
 * Ready to be swapped via {@code tripmint.bus-provider.type=<partner>} without touching orchestrators (US-T32).
 */
@Component
@ConditionalOnProperty(name = "tripmint.bus-provider.type", havingValue = "stub", matchIfMissing = true)
public class StubBusProvider implements TransportProvider {

	private static final String PROVIDER_NAME = "stub-bus";

	@Override
	public TransportMode mode() {
		return TransportMode.BUS;
	}

	@Override
	public String providerName() {
		return PROVIDER_NAME;
	}

	@Override
	public List<TransportOption> search(TripCompareRequest request) {
		String pair = request.origin() + "-" + request.destination();
		boolean roundTrip = request.returnDate() != null;
		int pax = request.passengers();
		int multiplier = roundTrip ? 2 : 1;

		int oneWayMinutes = switch (pair) {
			case "PAR-BRU", "CDG-BRU" -> 230;
			case "PAR-LON", "CDG-LHR", "LON-PAR" -> 470;
			case "PAR-AMS", "CDG-AMS" -> 420;
			default -> 540;
		};

		BigDecimal unitPrice = switch (pair) {
			case "PAR-BRU", "CDG-BRU" -> new BigDecimal("19.00");
			case "PAR-LON", "CDG-LHR", "LON-PAR" -> new BigDecimal("29.00");
			case "PAR-AMS", "CDG-AMS" -> new BigDecimal("25.00");
			default -> new BigDecimal("34.00");
		};

		BigDecimal flixPrice = unitPrice
				.multiply(BigDecimal.valueOf((long) multiplier * pax))
				.setScale(2, RoundingMode.HALF_UP);
		BigDecimal blaBlaPrice = flixPrice
				.multiply(new BigDecimal("0.88"))
				.setScale(2, RoundingMode.HALF_UP);

		String dep = request.departureDate().toString();
		String ret = roundTrip ? request.returnDate().toString() : null;
		String key = pair.toLowerCase();

		List<TransportSegment> directSegments = roundTrip
				? List.of(
						new TransportSegment(request.origin(), request.destination(), dep + "T07:30", dep + "T15:20", oneWayMinutes, "FlixBus", "FB 712"),
						new TransportSegment(request.destination(), request.origin(), ret + "T11:00", ret + "T18:50", oneWayMinutes, "FlixBus", "FB 719"))
				: List.of(
						new TransportSegment(request.origin(), request.destination(), dep + "T07:30", dep + "T15:20", oneWayMinutes, "FlixBus", "FB 712"));

		List<TransportSegment> stopSegments = roundTrip
				? List.of(
						new TransportSegment(request.origin(), "LIL", dep + "T08:00", dep + "T11:00", 180, "BlaBlaCar Bus", "BB 304"),
						new TransportSegment("LIL", request.destination(), dep + "T12:00", dep + "T17:10", oneWayMinutes - 160, "BlaBlaCar Bus", "BB 318"),
						new TransportSegment(request.destination(), request.origin(), ret + "T09:00", ret + "T18:10", oneWayMinutes + 80, "BlaBlaCar Bus", "BB 325"))
				: List.of(
						new TransportSegment(request.origin(), "LIL", dep + "T08:00", dep + "T11:00", 180, "BlaBlaCar Bus", "BB 304"),
						new TransportSegment("LIL", request.destination(), dep + "T12:00", dep + "T17:10", oneWayMinutes - 160, "BlaBlaCar Bus", "BB 318"));

		return List.of(
				new BusTransportOption(
						"bus-" + key + "-flixbus",
						PROVIDER_NAME,
						"FlixBus",
						flixPrice,
						"EUR",
						oneWayMinutes * multiplier,
						0,
						directSegments),
				new BusTransportOption(
						"bus-" + key + "-blablacar",
						PROVIDER_NAME,
						"BlaBlaCar Bus",
						blaBlaPrice,
						"EUR",
						(oneWayMinutes + 80) * multiplier,
						1,
						stopSegments));
	}
}
