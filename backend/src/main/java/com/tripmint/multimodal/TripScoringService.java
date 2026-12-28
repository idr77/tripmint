package com.tripmint.multimodal;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Computes normalized 0..100 multimodal scores and sorts options using explicit {@link Comparator}s.
 */
@Service
public class TripScoringService {

	private static final Comparator<TripCompareOptionResponse> RANK_ORDER = Comparator
			.comparingDouble(TripCompareOptionResponse::score).reversed()
			.thenComparing(TripCompareOptionResponse::totalTripPrice)
			.thenComparingInt(TripCompareOptionResponse::totalDurationMinutes)
			.thenComparing(TripCompareOptionResponse::id);

	public List<TripCompareOptionResponse> scoreAndSort(
			List<ScoredCandidate> candidates,
			TripSortMode sortMode) {
		if (candidates.isEmpty()) {
			return List.of();
		}

		BigDecimal minPrice = candidates.stream()
				.map(ScoredCandidate::totalTripPrice)
				.min(BigDecimal::compareTo)
				.orElse(BigDecimal.ZERO);
		BigDecimal maxPrice = candidates.stream()
				.map(ScoredCandidate::totalTripPrice)
				.max(BigDecimal::compareTo)
				.orElse(minPrice);
		int minDuration = candidates.stream()
				.mapToInt(c -> c.option().durationMinutes())
				.min()
				.orElse(0);
		int maxDuration = candidates.stream()
				.mapToInt(c -> c.option().durationMinutes())
				.max()
				.orElse(minDuration);

		double priceSpan = maxPrice.subtract(minPrice).doubleValue();
		double durationSpan = maxDuration - minDuration;

		return candidates.stream()
				.map(candidate -> {
					double priceScore = priceSpan == 0.0
							? 1.0
							: maxPrice.subtract(candidate.totalTripPrice()).doubleValue() / priceSpan;
					double durationScore = durationSpan == 0.0
							? 1.0
							: (maxDuration - candidate.option().durationMinutes()) / durationSpan;
					double stopsScore = 1.0 / (1.0 + Math.max(0, candidate.option().stops()));
					double rawScore = 100.0 * (
							sortMode.priceWeight() * priceScore
									+ sortMode.durationWeight() * durationScore
									+ sortMode.stopsWeight() * stopsScore);
					double roundedScore = BigDecimal.valueOf(rawScore)
							.setScale(1, RoundingMode.HALF_UP)
							.doubleValue();
					return toResponse(candidate, roundedScore);
				})
				.sorted(RANK_ORDER)
				.toList();
	}

	private TripCompareOptionResponse toResponse(ScoredCandidate candidate, double score) {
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
				candidate.originCode());
	}

	public record ScoredCandidate(
			TransportOption option,
			BigDecimal stayPrice,
			String stayLabel,
			StayEstimate stayDetails,
			BigDecimal totalTripPrice,
			List<BookingLink> bookingLinks,
			String originCode) {

		public ScoredCandidate(
				TransportOption option,
				BigDecimal stayPrice,
				String stayLabel,
				StayEstimate stayDetails,
				BigDecimal totalTripPrice,
				List<BookingLink> bookingLinks) {
			this(option, stayPrice, stayLabel, stayDetails, totalTripPrice, bookingLinks, null);
		}

		public ScoredCandidate(
				TransportOption option,
				BigDecimal stayPrice,
				String stayLabel,
				BigDecimal totalTripPrice) {
			this(option, stayPrice, stayLabel, null, totalTripPrice, List.of(), null);
		}
	}
}
