package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Deterministic stub stay estimator for global trip budgeting (US-F11 / US-T18 / US-T22).
 */
@Component
public class StubStayProvider implements StayProvider {

	@Override
	public String providerName() {
		return "stub-stay";
	}

	@Override
	public Optional<StayEstimate> estimate(TripCompareRequest request, int nights) {
		if (!request.includeStay() || nights <= 0) {
			return Optional.empty();
		}
		BigDecimal nightlyBase = switch (request.destination()) {
			case "LON", "LHR", "LGW", "STN", "NYC", "JFK" -> new BigDecimal("95.00");
			case "LIS", "OPO", "MAD", "BCN" -> new BigDecimal("68.00");
			case "ROM", "FCO", "MIL", "MXP" -> new BigDecimal("82.00");
			default -> new BigDecimal("75.00");
		};
		String propertyName = switch (request.destination()) {
			case "LON", "LHR", "LGW", "STN" -> "The Mint Bloomsbury";
			case "LIS", "OPO" -> "Casa Sol Lisboa";
			case "ROM", "FCO" -> "Palazzo Navona Suite";
			default -> "Hôtel Lagon Centre";
		};
		String neighborhood = switch (request.destination()) {
			case "LON", "LHR", "LGW", "STN" -> "Bloomsbury / Soho";
			case "LIS", "OPO" -> "Baixa / Chiado";
			case "ROM", "FCO" -> "Centro Storico";
			default -> "Centre-ville";
		};
		int rooms = (int) Math.ceil(request.passengers() / 2.0);
		BigDecimal total = nightlyBase
				.multiply(BigDecimal.valueOf((long) nights * rooms))
				.setScale(2, RoundingMode.HALF_UP);
		String label = nights == 1
				? "Hôtel centre (1 nuit)"
				: "Hôtel centre (" + nights + " nuits)";
		return Optional.of(new StayEstimate(
				label,
				propertyName,
				"Hôtel 3*",
				neighborhood,
				nightlyBase,
				rooms,
				nights,
				total,
				"EUR"));
	}
}
