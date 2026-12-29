package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Deterministic stub train provider for V3/V4 multimodal comparison (US-T18 / US-T22).
 * Replaced automatically when {@code tripmint.train-provider.type=navitia} (US-T31).
 */
@Component
@ConditionalOnProperty(name = "tripmint.train-provider.type", havingValue = "stub", matchIfMissing = true)
public class StubTrainProvider implements TransportProvider {

	private static final String PROVIDER_NAME = "stub-train";

	@Override
	public TransportMode mode() {
		return TransportMode.TRAIN;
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

		String carrier = switch (pair) {
			case "PAR-LON", "CDG-LHR", "CDG-STN", "LON-PAR" -> "Eurostar";
			case "PAR-BRU", "CDG-BRU", "PAR-AMS", "CDG-AMS" -> "Thalys / Eurostar";
			case "PAR-MIL", "CDG-MIL", "PAR-ROM", "CDG-FCO" -> "Trenitalia / TGV INOUI";
			default -> "TGV / Intercités";
		};

		int directMinutes = switch (pair) {
			case "PAR-LON", "CDG-LHR", "LON-PAR" -> 140;
			case "PAR-BRU", "CDG-BRU" -> 82;
			case "PAR-AMS", "CDG-AMS" -> 200;
			case "PAR-MAD", "CDG-MAD", "PAR-BCN", "CDG-BCN" -> 390;
			default -> 260;
		};

		BigDecimal directUnit = switch (pair) {
			case "PAR-LON", "CDG-LHR", "LON-PAR" -> new BigDecimal("59.00");
			case "PAR-BRU", "CDG-BRU" -> new BigDecimal("35.00");
			case "PAR-AMS", "CDG-AMS" -> new BigDecimal("49.00");
			case "PAR-MAD", "CDG-MAD", "PAR-BCN", "CDG-BCN" -> new BigDecimal("79.00");
			default -> new BigDecimal("64.00");
		};

		BigDecimal directPrice = directUnit
				.multiply(BigDecimal.valueOf((long) multiplier * pax))
				.setScale(2, RoundingMode.HALF_UP);
		BigDecimal ecoPrice = directPrice
				.multiply(new BigDecimal("0.78"))
				.setScale(2, RoundingMode.HALF_UP);

		String key = pair.toLowerCase();
		String dep = request.departureDate().toString();
		String ret = roundTrip ? request.returnDate().toString() : null;

		List<TransportSegment> directSegments = roundTrip
				? List.of(
						new TransportSegment(request.origin(), request.destination(), dep + "T08:13", dep + "T10:33", directMinutes, carrier, "ES 9009"),
						new TransportSegment(request.destination(), request.origin(), ret + "T17:31", ret + "T19:51", directMinutes, carrier, "ES 9044"))
				: List.of(
						new TransportSegment(request.origin(), request.destination(), dep + "T08:13", dep + "T10:33", directMinutes, carrier, "ES 9009"));

		List<TransportSegment> stopSegments = roundTrip
				? List.of(
						new TransportSegment(request.origin(), "BRU", dep + "T07:55", dep + "T09:17", 82, carrier, "TH 9311"),
						new TransportSegment("BRU", request.destination(), dep + "T10:02", dep + "T11:20", directMinutes - 17, carrier, "ES 9125"),
						new TransportSegment(request.destination(), request.origin(), ret + "T16:04", ret + "T19:29", directMinutes + 65, carrier, "ES 9140"))
				: List.of(
						new TransportSegment(request.origin(), "BRU", dep + "T07:55", dep + "T09:17", 82, carrier, "TH 9311"),
						new TransportSegment("BRU", request.destination(), dep + "T10:02", dep + "T11:20", directMinutes - 17, carrier, "ES 9125"));

		return List.of(
				new TrainTransportOption(
						"train-" + key + "-direct",
						PROVIDER_NAME,
						carrier,
						directPrice,
						"EUR",
						directMinutes * multiplier,
						0,
						directSegments),
				new TrainTransportOption(
						"train-" + key + "-1stop",
						PROVIDER_NAME,
						carrier + " (corresp.)",
						ecoPrice,
						"EUR",
						(directMinutes + 65) * multiplier,
						1,
						stopSegments));
	}
}
