package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Deterministic stub train provider for V3 multimodal comparison (US-T18).
 */
@Component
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
		return List.of(
				new TrainTransportOption(
						"train-" + key + "-direct",
						PROVIDER_NAME,
						carrier,
						directPrice,
						"EUR",
						directMinutes * multiplier,
						0),
				new TrainTransportOption(
						"train-" + key + "-1stop",
						PROVIDER_NAME,
						carrier + " (corresp.)",
						ecoPrice,
						"EUR",
						(directMinutes + 65) * multiplier,
						1));
	}
}
