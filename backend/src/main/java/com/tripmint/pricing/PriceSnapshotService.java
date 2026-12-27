package com.tripmint.pricing;

import com.tripmint.common.CabinClass;
import com.tripmint.pricing.PriceSnapshot;
import com.tripmint.pricing.PriceTrendPoint;
import com.tripmint.pricing.PriceTrendResponse;
import com.tripmint.pricing.PriceVerdict;
import com.tripmint.pricing.SnapshotSource;
import com.tripmint.pricing.PriceSnapshotRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PriceSnapshotService {

	public static final int DEFAULT_WINDOW_DAYS = 30;
	public static final int MIN_SAMPLES_FOR_VERDICT = 3;
	private static final String DEFAULT_CURRENCY = "EUR";
	private static final BigDecimal HUNDRED = new BigDecimal("100");
	private static final BigDecimal GOOD_DEAL_THRESHOLD_PERCENT = new BigDecimal("-10.0");
	private static final BigDecimal HIGH_PRICE_THRESHOLD_PERCENT = new BigDecimal("10.0");

	private final PriceSnapshotRepository priceSnapshotRepository;
	private final Clock clock;

	public PriceSnapshotService(PriceSnapshotRepository priceSnapshotRepository, Clock clock) {
		this.priceSnapshotRepository = priceSnapshotRepository;
		this.clock = clock;
	}

	@Transactional
	public PriceSnapshot recordSnapshot(
			String origin,
			String destination,
			LocalDate departureDate,
			LocalDate returnDate,
			CabinClass cabinClass,
			BigDecimal price,
			String currency,
			String provider,
			SnapshotSource source) {
		if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
			throw new IllegalArgumentException("Snapshot price must be strictly positive");
		}
		PriceSnapshot snapshot = new PriceSnapshot(
				normalizeCode(origin),
				normalizeCode(destination),
				departureDate,
				returnDate,
				cabinClass == null ? CabinClass.ECONOMY : cabinClass,
				price.setScale(2, RoundingMode.HALF_UP),
				currency == null || currency.isBlank() ? DEFAULT_CURRENCY : currency.trim().toUpperCase(Locale.ROOT),
				provider,
				source == null ? SnapshotSource.SEARCH : source,
				clock.instant());
		return priceSnapshotRepository.save(snapshot);
	}

	@Transactional(readOnly = true)
	public PriceTrendResponse getPriceTrend(
			String origin,
			String destination,
			CabinClass cabinClass,
			BigDecimal currentPrice,
			int windowDays) {
		String normalizedOrigin = normalizeCode(origin);
		String normalizedDestination = normalizeCode(destination);
		if (normalizedOrigin.equals(normalizedDestination)) {
			throw new IllegalArgumentException("Destination must be different from origin");
		}
		CabinClass effectiveCabin = cabinClass == null ? CabinClass.ECONOMY : cabinClass;
		int effectiveWindowDays = Math.clamp(windowDays, 7, 90);
		Instant since = clock.instant().minus(Duration.ofDays(effectiveWindowDays));

		List<PriceSnapshotRepository.DailyPriceTrendRow> rows = priceSnapshotRepository.findDailyPriceTrends(
				normalizedOrigin,
				normalizedDestination,
				effectiveCabin.name(),
				since);

		if (rows.isEmpty()) {
			return new PriceTrendResponse(
					normalizedOrigin,
					normalizedDestination,
					effectiveCabin,
					DEFAULT_CURRENCY,
					effectiveWindowDays,
					0,
					null,
					null,
					null,
					null,
					scalePrice(currentPrice),
					null,
					null,
					PriceVerdict.INSUFFICIENT_DATA,
					List.of());
		}

		PriceSnapshotRepository.DailyPriceTrendRow latestRow = rows.getLast();
		int sampleCount = (int) latestRow.getSampleCount();
		BigDecimal avgPrice = scalePrice(latestRow.getAvgWindow());
		BigDecimal minPrice = scalePrice(latestRow.getMinWindow());
		BigDecimal maxPrice = scalePrice(latestRow.getMaxWindow());
		BigDecimal rollingAvg7d = scalePrice(latestRow.getRollingAvg7d());
		BigDecimal scaledCurrentPrice = scalePrice(currentPrice);

		BigDecimal deltaFromAvg = null;
		BigDecimal deltaPercent = null;
		PriceVerdict verdict = PriceVerdict.INSUFFICIENT_DATA;

		if (scaledCurrentPrice != null && avgPrice != null && avgPrice.compareTo(BigDecimal.ZERO) > 0) {
			deltaFromAvg = scaledCurrentPrice.subtract(avgPrice).setScale(2, RoundingMode.HALF_UP);
			deltaPercent = deltaFromAvg
					.multiply(HUNDRED)
					.divide(avgPrice, 1, RoundingMode.HALF_UP);
			if (sampleCount >= MIN_SAMPLES_FOR_VERDICT) {
				verdict = classifyVerdict(deltaPercent);
			}
		}

		List<PriceTrendPoint> points = rows.stream()
				.map(row -> new PriceTrendPoint(
						row.getSnapshotDate(),
						scalePrice(row.getDailyMinPrice()),
						scalePrice(row.getRollingAvg7d()),
						scalePrice(row.getDeltaFromPrevious())))
				.toList();

		return new PriceTrendResponse(
				normalizedOrigin,
				normalizedDestination,
				effectiveCabin,
				DEFAULT_CURRENCY,
				effectiveWindowDays,
				sampleCount,
				avgPrice,
				minPrice,
				maxPrice,
				rollingAvg7d,
				scaledCurrentPrice,
				deltaFromAvg,
				deltaPercent,
				verdict,
				points);
	}

	private PriceVerdict classifyVerdict(BigDecimal deltaPercent) {
		if (deltaPercent.compareTo(GOOD_DEAL_THRESHOLD_PERCENT) <= 0) {
			return PriceVerdict.GOOD_DEAL;
		}
		if (deltaPercent.compareTo(HIGH_PRICE_THRESHOLD_PERCENT) >= 0) {
			return PriceVerdict.HIGH;
		}
		return PriceVerdict.FAIR;
	}

	private static String normalizeCode(String value) {
		return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
	}

	private static BigDecimal scalePrice(BigDecimal value) {
		return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
	}
}
