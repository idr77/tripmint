package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Computes normalized 0..100 multimodal scores (including CO2 / door-to-door GREEN mode)
 * and sorts options using explicit {@link Comparator}s.
 */
@Service
public class TripScoringService {

	private static final Comparator<TripCompareOptionResponse> RANK_ORDER = Comparator
			.comparingDouble(TripCompareOptionResponse::score).reversed()
			.thenComparing(TripCompareOptionResponse::totalTripPrice)
			.thenComparingInt(TripCompareOptionResponse::totalDurationMinutes)
			.thenComparing(TripCompareOptionResponse::id);

	private final TripMetricsEstimator metricsEstimator;

	public TripScoringService() {
		this(new TripMetricsEstimator());
	}

	@Autowired
	public TripScoringService(TripMetricsEstimator metricsEstimator) {
		this.metricsEstimator = metricsEstimator == null ? new TripMetricsEstimator() : metricsEstimator;
	}

	public List<TripCompareOptionResponse> scoreAndSort(
			List<ScoredCandidate> candidates,
			TripSortMode sortMode) {
		if (candidates.isEmpty()) {
			return List.of();
		}

		List<EnrichedCandidate> enriched = candidates.stream()
				.map(candidate -> new EnrichedCandidate(
						candidate,
						metricsEstimator.estimateCo2Kg(
								candidate.option().mode(),
								candidate.option().durationMinutes(),
								candidate.option().stops(),
								candidate.passengers()),
						metricsEstimator.estimateDoorToDoorMinutes(
								candidate.option().mode(),
								candidate.option().durationMinutes(),
								candidate.roundTrip())))
				.toList();

		boolean useDoorToDoor = sortMode == TripSortMode.GREEN;

		BigDecimal minPrice = enriched.stream()
				.map(e -> e.candidate().totalTripPrice())
				.min(BigDecimal::compareTo)
				.orElse(BigDecimal.ZERO);
		BigDecimal maxPrice = enriched.stream()
				.map(e -> e.candidate().totalTripPrice())
				.max(BigDecimal::compareTo)
				.orElse(minPrice);
		int minDuration = enriched.stream()
				.mapToInt(e -> useDoorToDoor ? e.doorToDoorMinutes() : e.candidate().option().durationMinutes())
				.min()
				.orElse(0);
		int maxDuration = enriched.stream()
				.mapToInt(e -> useDoorToDoor ? e.doorToDoorMinutes() : e.candidate().option().durationMinutes())
				.max()
				.orElse(minDuration);
		double minCo2 = enriched.stream()
				.mapToDouble(EnrichedCandidate::estimatedCo2Kg)
				.min()
				.orElse(0.0);
		double maxCo2 = enriched.stream()
				.mapToDouble(EnrichedCandidate::estimatedCo2Kg)
				.max()
				.orElse(minCo2);

		double priceSpan = maxPrice.subtract(minPrice).doubleValue();
		double durationSpan = maxDuration - minDuration;
		double co2Span = maxCo2 - minCo2;

		return enriched.stream()
				.map(entry -> {
					ScoredCandidate candidate = entry.candidate();
					int effectiveDuration = useDoorToDoor
							? entry.doorToDoorMinutes()
							: candidate.option().durationMinutes();
					double priceScore = priceSpan == 0.0
							? 1.0
							: maxPrice.subtract(candidate.totalTripPrice()).doubleValue() / priceSpan;
					double durationScore = durationSpan == 0.0
							? 1.0
							: (maxDuration - effectiveDuration) / durationSpan;
					double stopsScore = 1.0 / (1.0 + Math.max(0, candidate.option().stops()));
					double co2Score = co2Span == 0.0
							? 1.0
							: (maxCo2 - entry.estimatedCo2Kg()) / co2Span;
					double rawScore = 100.0 * (
							sortMode.priceWeight() * priceScore
									+ sortMode.durationWeight() * durationScore
									+ sortMode.stopsWeight() * stopsScore
									+ sortMode.co2Weight() * co2Score);
					double roundedScore = BigDecimal.valueOf(rawScore)
							.setScale(1, RoundingMode.HALF_UP)
							.doubleValue();
					return toResponse(entry, roundedScore);
				})
				.sorted(RANK_ORDER)
				.toList();
	}

	private TripCompareOptionResponse toResponse(EnrichedCandidate entry, double score) {
		ScoredCandidate candidate = entry.candidate();
		TransportOption option = candidate.option();
		// Exhaustive pattern-matching switch over the sealed TransportOption hierarchy.
		String carrierLabel = switch (option) {
			case FlightTransportOption f -> f.carrierName();
			case TrainTransportOption t -> t.carrierName();
			case BusTransportOption b -> b.carrierName();
		};
		return new TripCompareOptionResponse(
				option.id(),
				option.mode(),
				option.provider(),
				carrierLabel,
				option.price(),
				candidate.stayPrice(),
				candidate.stayLabel(),
				candidate.stayDetails(),
				candidate.totalTripPrice(),
				option.currency(),
				option.durationMinutes(),
				option.stops(),
				score,
				option.segments(),
				candidate.bookingLinks(),
				option.priceType(),
				candidate.originCode(),
				entry.estimatedCo2Kg(),
				entry.doorToDoorMinutes());
	}

	private record EnrichedCandidate(
			ScoredCandidate candidate,
			double estimatedCo2Kg,
			int doorToDoorMinutes) {
	}

	public record ScoredCandidate(
			TransportOption option,
			BigDecimal stayPrice,
			String stayLabel,
			StayEstimate stayDetails,
			BigDecimal totalTripPrice,
			List<BookingLink> bookingLinks,
			String originCode,
			int passengers,
			boolean roundTrip) {

		public ScoredCandidate(
				TransportOption option,
				BigDecimal stayPrice,
				String stayLabel,
				StayEstimate stayDetails,
				BigDecimal totalTripPrice,
				List<BookingLink> bookingLinks,
				String originCode) {
			this(option, stayPrice, stayLabel, stayDetails, totalTripPrice, bookingLinks, originCode, 1, false);
		}

		public ScoredCandidate(
				TransportOption option,
				BigDecimal stayPrice,
				String stayLabel,
				StayEstimate stayDetails,
				BigDecimal totalTripPrice,
				List<BookingLink> bookingLinks) {
			this(option, stayPrice, stayLabel, stayDetails, totalTripPrice, bookingLinks, null, 1, false);
		}

		public ScoredCandidate(
				TransportOption option,
				BigDecimal stayPrice,
				String stayLabel,
				BigDecimal totalTripPrice) {
			this(option, stayPrice, stayLabel, null, totalTripPrice, List.of(), null, 1, false);
		}
	}
}
