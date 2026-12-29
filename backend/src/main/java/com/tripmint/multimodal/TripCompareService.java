package com.tripmint.multimodal;

import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Orchestrates multimodal transport and stay strategies without holding any JDBC transaction.
 */
@Service
public class TripCompareService {

	private static final Logger log = LoggerFactory.getLogger(TripCompareService.class);

	private final List<TransportProvider> transportProviders;
	private final StayProvider stayProvider;
	private final TripScoringService scoringService;

	public TripCompareService(
			List<TransportProvider> transportProviders,
			StayProvider stayProvider,
			TripScoringService scoringService) {
		this.transportProviders = List.copyOf(transportProviders);
		this.stayProvider = stayProvider;
		this.scoringService = scoringService;
	}

	public TripCompareResponse compare(TripCompareRequest request) {
		validateDates(request);

		int nights = request.returnDate() == null
				? 0
				: (int) Math.max(0, ChronoUnit.DAYS.between(request.departureDate(), request.returnDate()));
		Set<TransportMode> requestedModes = EnumSet.copyOf(request.includeModes());
		List<TransportProvider> activeProviders = transportProviders.stream()
				.filter(provider -> requestedModes.contains(provider.mode()))
				.toList();

		List<String> degradedProviders = new ArrayList<>();
		List<TransportOption> allOptions = new ArrayList<>();
		int failedProviders = 0;
		int timeoutFailures = 0;
		ProviderTimeoutException lastTimeout = null;
		ExternalProviderException lastProviderError = null;

		for (TransportProvider provider : activeProviders) {
			try {
				allOptions.addAll(provider.search(request));
			} catch (ProviderTimeoutException ex) {
				failedProviders++;
				timeoutFailures++;
				lastTimeout = ex;
				degradedProviders.add(provider.providerName());
				log.warn("Transport provider '{}' timed out during compare: {}", provider.providerName(), ex.getMessage());
			} catch (RuntimeException ex) {
				failedProviders++;
				lastProviderError = ex instanceof ExternalProviderException epe
						? epe
						: new ExternalProviderException("Provider failed: " + provider.providerName(), ex);
				degradedProviders.add(provider.providerName());
				log.warn("Transport provider '{}' failed during compare: {}", provider.providerName(), ex.getMessage());
			}
		}

		if (!activeProviders.isEmpty() && failedProviders == activeProviders.size()) {
			if (timeoutFailures == failedProviders && lastTimeout != null) {
				throw lastTimeout;
			}
			throw lastProviderError != null
					? lastProviderError
					: new ExternalProviderException("All transport providers failed");
		}

		Optional<StayEstimate> stayEstimate = Optional.empty();
		if (request.includeStay() && nights > 0) {
			try {
				stayEstimate = stayProvider.estimate(request, nights);
			} catch (RuntimeException ex) {
				degradedProviders.add(stayProvider.providerName());
				log.warn("Stay provider '{}' failed during compare: {}", stayProvider.providerName(), ex.getMessage());
			}
		}

		BigDecimal stayPrice = stayEstimate.map(StayEstimate::totalPrice).orElse(null);
		String stayLabel = stayEstimate.map(StayEstimate::label).orElse(null);

		List<TripScoringService.ScoredCandidate> allCandidates = allOptions.stream()
				.map(option -> {
					BigDecimal total = stayPrice == null ? option.price() : option.price().add(stayPrice);
					return new TripScoringService.ScoredCandidate(option, stayPrice, stayLabel, total);
				})
				.toList();

		List<TripScoringService.ScoredCandidate> withinBudget = request.maxBudget() == null
				? allCandidates
				: allCandidates.stream()
						.filter(candidate -> candidate.totalTripPrice().compareTo(request.maxBudget()) <= 0)
						.toList();
		int filteredOutByBudget = allCandidates.size() - withinBudget.size();

		List<TripCompareOptionResponse> ranked = scoringService.scoreAndSort(withinBudget, request.sortBy());
		TripCompareMeta meta = new TripCompareMeta(
				request.origin(),
				request.destination(),
				request.departureDate(),
				request.returnDate(),
				nights,
				request.passengers(),
				request.maxBudget(),
				request.sortBy(),
				ranked.size(),
				filteredOutByBudget,
				List.copyOf(degradedProviders));
		return new TripCompareResponse(meta, ranked);
	}

	private void validateDates(TripCompareRequest request) {
		if (request.origin().equals(request.destination())) {
			throw new IllegalArgumentException("origin and destination must be different");
		}
		if (request.returnDate() != null && request.returnDate().isBefore(request.departureDate())) {
			throw new IllegalArgumentException("returnDate must be on or after departureDate");
		}
	}
}
