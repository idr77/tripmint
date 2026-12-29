package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Deterministic stub stay estimator supporting stay type/tier options and multi-offer selection
 * (US-F11 / US-F22 / US-F26 / US-T29 / US-T33).
 */
@Component
@ConditionalOnProperty(name = "tripmint.stay-provider.type", havingValue = "stub", matchIfMissing = true)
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
		BigDecimal baseNightly = switch (request.destination()) {
			case "LON", "LHR", "LGW", "STN", "NYC", "JFK" -> new BigDecimal("95.00");
			case "LIS", "OPO", "MAD", "BCN" -> new BigDecimal("68.00");
			case "ROM", "FCO", "MIL", "MXP" -> new BigDecimal("82.00");
			default -> new BigDecimal("75.00");
		};
		BigDecimal typeMultiplier = switch (request.stayType()) {
			case HOTEL -> BigDecimal.ONE;
			case APARTMENT -> new BigDecimal("1.15");
			case HOSTEL -> new BigDecimal("0.48");
		};
		BigDecimal tierMultiplier = switch (request.stayTier()) {
			case BUDGET -> new BigDecimal("0.78");
			case STANDARD -> BigDecimal.ONE;
			case COMFORT -> new BigDecimal("1.45");
		};
		BigDecimal nightly = baseNightly
				.multiply(typeMultiplier)
				.multiply(tierMultiplier)
				.setScale(2, RoundingMode.HALF_UP);

		int units = switch (request.stayType()) {
			case APARTMENT -> (int) Math.ceil(request.passengers() / 4.0);
			case HOSTEL -> request.passengers();
			case HOTEL -> (int) Math.ceil(request.passengers() / 2.0);
		};
		BigDecimal total = nightly
				.multiply(BigDecimal.valueOf((long) nights * units))
				.setScale(2, RoundingMode.HALF_UP);

		String category = switch (request.stayType()) {
			case HOTEL -> switch (request.stayTier()) {
				case BUDGET -> "Hôtel 2*";
				case STANDARD -> "Hôtel 3*";
				case COMFORT -> "Hôtel 4*";
			};
			case APARTMENT -> switch (request.stayTier()) {
				case BUDGET -> "Studio éco";
				case STANDARD -> "Appartement centre";
				case COMFORT -> "Appartement standing";
			};
			case HOSTEL -> switch (request.stayTier()) {
				case BUDGET -> "Auberge dortoir";
				case STANDARD -> "Auberge confort";
				case COMFORT -> "Auberge chambre privée";
			};
		};
		String propertyName = switch (request.stayType()) {
			case HOTEL -> switch (request.destination()) {
				case "LON", "LHR", "LGW", "STN" -> "The Mint Bloomsbury";
				case "LIS", "OPO" -> "Casa Sol Lisboa";
				case "ROM", "FCO" -> "Palazzo Navona Suite";
				default -> "Hôtel Lagon Centre";
			};
			case APARTMENT -> "Appart' Soleil " + request.destination();
			case HOSTEL -> "Sunny Hostel " + request.destination();
		};
		String neighborhood = switch (request.destination()) {
			case "LON", "LHR", "LGW", "STN" -> "Bloomsbury / Soho";
			case "LIS", "OPO" -> "Baixa / Chiado";
			case "ROM", "FCO" -> "Centro Storico";
			default -> "Centre-ville";
		};
		String label = nights == 1
				? category + " (1 nuit)"
				: category + " (" + nights + " nuits)";

		return Optional.of(new StayEstimate(
				label,
				propertyName,
				category,
				neighborhood,
				nightly,
				units,
				nights,
				total,
				"EUR"));
	}

	@Override
	public List<StayOption> listOptions(TripCompareRequest request, int nights) {
		Optional<StayEstimate> baseOpt = estimate(request, nights);
		if (baseOpt.isEmpty()) {
			return List.of();
		}
		StayEstimate base = baseOpt.get();
		String destKey = request.destination().toLowerCase();
		String checkin = request.departureDate().toString();
		String checkout = request.returnDate() != null
				? request.returnDate().toString()
				: request.departureDate().plusDays(nights).toString();
		String bookingUrl = "https://www.booking.com/searchresults.html?ss="
				+ URLEncoder.encode(request.destination(), StandardCharsets.UTF_8)
				+ "&checkin=" + checkin
				+ "&checkout=" + checkout
				+ "&group_adults=" + request.passengers();

		BigDecimal valueNightly = base.nightlyPrice().multiply(new BigDecimal("0.88")).setScale(2, RoundingMode.HALF_UP);
		BigDecimal valueTotal = valueNightly.multiply(BigDecimal.valueOf((long) nights * base.rooms())).setScale(2, RoundingMode.HALF_UP);

		BigDecimal boutiqueNightly = base.nightlyPrice().multiply(new BigDecimal("1.24")).setScale(2, RoundingMode.HALF_UP);
		BigDecimal boutiqueTotal = boutiqueNightly.multiply(BigDecimal.valueOf((long) nights * base.rooms())).setScale(2, RoundingMode.HALF_UP);

		return List.of(
				new StayOption(
						"stay-" + destKey + "-value",
						base.propertyName() + " Express",
						base.category(),
						base.neighborhood(),
						valueNightly,
						base.rooms(),
						nights,
						valueTotal,
						base.currency(),
						8.1,
						340,
						false,
						bookingUrl,
						PriceType.DEMO),
				new StayOption(
						"stay-" + destKey + "-standard",
						base.propertyName(),
						base.category(),
						base.neighborhood(),
						base.nightlyPrice(),
						base.rooms(),
						nights,
						base.totalPrice(),
						base.currency(),
						8.7,
						612,
						true,
						bookingUrl,
						PriceType.DEMO),
				new StayOption(
						"stay-" + destKey + "-boutique",
						base.propertyName() + " Boutique",
						base.category() + " Supérieur",
						base.neighborhood(),
						boutiqueNightly,
						base.rooms(),
						nights,
						boutiqueTotal,
						base.currency(),
						9.2,
						218,
						true,
						bookingUrl,
						PriceType.DEMO));
	}
}
