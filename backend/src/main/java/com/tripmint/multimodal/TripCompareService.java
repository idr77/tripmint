package com.tripmint.multimodal;

import com.tripmint.common.ExternalProviderException;
import com.tripmint.common.ProviderTimeoutException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Orchestrates multimodal transport and stay strategies concurrently using bounded Virtual Threads
 * (Java 25, US-T19) and enriches options with details, booking links and data source transparency (US-T22/T23/T25).
 */
@Service
public class TripCompareService {

	private static final Logger log = LoggerFactory.getLogger(TripCompareService.class);

	private final List<TransportProvider> transportProviders;
	private final StayProvider stayProvider;
	private final TripScoringService scoringService;
	private final TripCompareProperties properties;
	private final BookingLinkBuilder bookingLinkBuilder;

	public TripCompareService(
			List<TransportProvider> transportProviders,
			StayProvider stayProvider,
			TripScoringService scoringService) {
		this(transportProviders, stayProvider, scoringService, TripCompareProperties.defaults(), new DefaultBookingLinkBuilder());
	}

	public TripCompareService(
			List<TransportProvider> transportProviders,
			StayProvider stayProvider,
			TripScoringService scoringService,
			TripCompareProperties properties) {
		this(transportProviders, stayProvider, scoringService, properties, new DefaultBookingLinkBuilder());
	}

	@Autowired
	public TripCompareService(
			List<TransportProvider> transportProviders,
			StayProvider stayProvider,
			TripScoringService scoringService,
			TripCompareProperties properties,
			BookingLinkBuilder bookingLinkBuilder) {
		this.transportProviders = List.copyOf(transportProviders);
		this.stayProvider = stayProvider;
		this.scoringService = scoringService;
		this.properties = properties == null ? TripCompareProperties.defaults() : properties;
		this.bookingLinkBuilder = bookingLinkBuilder == null ? new DefaultBookingLinkBuilder() : bookingLinkBuilder;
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

		List<String> originCodes = new ArrayList<>();
		originCodes.add(request.origin());
		originCodes.addAll(request.alternativeOrigins());

		List<String> degradedProviders = new ArrayList<>();
		List<OriginOption> allOptions = new ArrayList<>();
		int failedCalls = 0;
		int totalCalls = 0;
		int timeoutFailures = 0;
		ProviderTimeoutException lastTimeout = null;
		ExternalProviderException lastProviderError = null;
		List<StayOption> stayOptions = List.of();
		Optional<StayEstimate> stayEstimate = Optional.empty();

		Semaphore concurrencyLimit = new Semaphore(properties.maxConcurrency());
		long timeoutMillis = properties.providerTimeout().toMillis();

		try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
			List<ProviderCall> transportCalls = new ArrayList<>();
			for (String originCode : originCodes) {
				TripCompareRequest originRequest = originCode.equals(request.origin())
						? request
						: request.withOrigin(originCode);
				for (TransportProvider provider : activeProviders) {
					transportCalls.add(new ProviderCall(
							originCode,
							originRequest,
							provider.providerName(),
							executor.submit(() -> runBounded(concurrencyLimit, () -> provider.search(originRequest)))));
				}
			}
			totalCalls = transportCalls.size();

			Future<List<StayOption>> stayFuture = (request.includeStay() && nights > 0)
					? executor.submit(() -> runBounded(concurrencyLimit, () -> stayProvider.listOptions(request, nights)))
					: null;

			boolean multiOrigin = originCodes.size() > 1;
			for (ProviderCall call : transportCalls) {
				String degradedLabel = multiOrigin
						? call.providerName() + "@" + call.originCode()
						: call.providerName();
				try {
					for (TransportOption option : call.future().get(timeoutMillis, TimeUnit.MILLISECONDS)) {
						allOptions.add(new OriginOption(call.originCode(), call.request(), option));
					}
				} catch (TimeoutException ex) {
					call.future().cancel(true);
					failedCalls++;
					timeoutFailures++;
					lastTimeout = new ProviderTimeoutException("Transport provider timed out: " + call.providerName(), ex);
					degradedProviders.add(degradedLabel);
					log.warn("Transport provider '{}' ({}) timed out after {} ms during compare", call.providerName(), call.originCode(), timeoutMillis);
				} catch (InterruptedException ex) {
					Thread.currentThread().interrupt();
					call.future().cancel(true);
					failedCalls++;
					timeoutFailures++;
					lastTimeout = new ProviderTimeoutException("Interrupted while waiting on " + call.providerName(), ex);
					degradedProviders.add(degradedLabel);
				} catch (ExecutionException ex) {
					Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
					failedCalls++;
					if (cause instanceof ProviderTimeoutException timeoutEx) {
						timeoutFailures++;
						lastTimeout = timeoutEx;
					} else if (cause instanceof ExternalProviderException providerEx) {
						lastProviderError = providerEx;
					} else {
						lastProviderError = new ExternalProviderException("Provider failed: " + call.providerName(), cause);
					}
					degradedProviders.add(degradedLabel);
					log.warn("Transport provider '{}' ({}) failed during compare: {}", call.providerName(), call.originCode(), cause.getMessage());
				}
			}

			if (stayFuture != null) {
				try {
					stayOptions = stayFuture.get(timeoutMillis, TimeUnit.MILLISECONDS);
					if (stayOptions != null && !stayOptions.isEmpty()) {
						StayOption defaultStay = stayOptions.size() > 1 ? stayOptions.get(1) : stayOptions.getFirst();
						String label = defaultStay.nights() == 1
								? defaultStay.category() + " (1 nuit)"
								: defaultStay.category() + " (" + defaultStay.nights() + " nuits)";
						stayEstimate = Optional.of(new StayEstimate(
								label,
								defaultStay.propertyName(),
								defaultStay.category(),
								defaultStay.neighborhood(),
								defaultStay.nightlyPrice(),
								defaultStay.rooms(),
								defaultStay.nights(),
								defaultStay.totalPrice(),
								defaultStay.currency()));
					} else {
						stayOptions = List.of();
					}
				} catch (TimeoutException ex) {
					stayFuture.cancel(true);
					degradedProviders.add(stayProvider.providerName());
					log.warn("Stay provider '{}' timed out after {} ms during compare", stayProvider.providerName(), timeoutMillis);
				} catch (InterruptedException ex) {
					Thread.currentThread().interrupt();
					stayFuture.cancel(true);
					degradedProviders.add(stayProvider.providerName());
				} catch (ExecutionException ex) {
					Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
					degradedProviders.add(stayProvider.providerName());
					log.warn("Stay provider '{}' failed during compare: {}", stayProvider.providerName(), cause.getMessage());
				}
			}
		}

		if (totalCalls > 0 && failedCalls == totalCalls) {
			if (timeoutFailures == failedCalls && lastTimeout != null) {
				throw lastTimeout;
			}
			throw lastProviderError != null
					? lastProviderError
					: new ExternalProviderException("All transport providers failed");
		}

		StayEstimate stayDetails = stayEstimate.orElse(null);
		BigDecimal stayPrice = stayEstimate.map(StayEstimate::totalPrice).orElse(null);
		String stayLabel = stayEstimate.map(StayEstimate::label).orElse(null);
		Optional<StayEstimate> resolvedStay = stayEstimate;

		boolean isRoundTrip = request.returnDate() != null;
		int passengers = request.passengers();
		List<TripScoringService.ScoredCandidate> allCandidates = allOptions.stream()
				.map(entry -> {
					TransportOption option = entry.option();
					BigDecimal total = stayPrice == null ? option.price() : option.price().add(stayPrice);
					List<BookingLink> links = bookingLinkBuilder.buildLinks(entry.request(), option, resolvedStay);
					return new TripScoringService.ScoredCandidate(
							option, stayPrice, stayLabel, stayDetails, total, links, entry.originCode(),
							passengers, isRoundTrip);
				})
				.toList();

		List<TripScoringService.ScoredCandidate> withinBudget = request.maxBudget() == null
				? allCandidates
				: allCandidates.stream()
						.filter(candidate -> candidate.totalTripPrice().compareTo(request.maxBudget()) <= 0)
						.toList();
		int filteredOutByBudget = allCandidates.size() - withinBudget.size();

		List<TripCompareOptionResponse> ranked = scoringService.scoreAndSort(withinBudget, request.sortBy());
		String dataSource = resolveDataSource(activeProviders);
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
				List.copyOf(degradedProviders),
				dataSource,
				Instant.now(),
				List.copyOf(originCodes));
		return new TripCompareResponse(meta, ranked, List.copyOf(stayOptions));
	}

	private String resolveDataSource(List<TransportProvider> activeProviders) {
		boolean hasDuffel = activeProviders.stream()
				.anyMatch(p -> p.providerName().toLowerCase().contains("duffel"));
		boolean hasTravelpayouts = activeProviders.stream()
				.anyMatch(p -> p.providerName().toLowerCase().contains("travelpayouts"));
		boolean hasNavitia = activeProviders.stream()
				.anyMatch(p -> p.providerName().toLowerCase().contains("navitia"));
		boolean hasTransitous = activeProviders.stream()
				.anyMatch(p -> p.providerName().toLowerCase().contains("transitous"));
		boolean hasStub = activeProviders.stream()
				.anyMatch(p -> p.providerName().toLowerCase().contains("stub"));
		if (hasTransitous && (hasDuffel || hasTravelpayouts || hasStub)) {
			return "HYBRID_TRANSITOUS";
		}
		if (hasTransitous) {
			return "TRANSITOUS_OPEN_DATA";
		}
		if (hasNavitia && (hasDuffel || hasTravelpayouts || hasStub)) {
			return "HYBRID_NAVITIA";
		}
		if (hasTravelpayouts && hasStub) {
			return "HYBRID_TRAVELPAYOUTS";
		}
		if (hasTravelpayouts) {
			return "TRAVELPAYOUTS_LIVE";
		}
		if (hasDuffel && hasStub) {
			return "HYBRID_DEMO";
		}
		if (hasNavitia) {
			return "NAVITIA_OPEN_DATA";
		}
		if (hasDuffel) {
			return "DUFFEL_SANDBOX";
		}
		return "STUB_DEMO";
	}

	private <T> T runBounded(Semaphore semaphore, ThrowingSupplier<T> task) throws Exception {
		semaphore.acquire();
		try {
			return task.get();
		} finally {
			semaphore.release();
		}
	}

	private void validateDates(TripCompareRequest request) {
		if (request.origin().equals(request.destination())) {
			throw new IllegalArgumentException("origin and destination must be different");
		}
		if (request.returnDate() != null && request.returnDate().isBefore(request.departureDate())) {
			throw new IllegalArgumentException("returnDate must be on or after departureDate");
		}
	}

	@FunctionalInterface
	private interface ThrowingSupplier<T> {
		T get() throws Exception;
	}

	private record ProviderCall(
			String originCode,
			TripCompareRequest request,
			String providerName,
			Future<List<TransportOption>> future) {
	}

	private record OriginOption(String originCode, TripCompareRequest request, TransportOption option) {
	}
}
