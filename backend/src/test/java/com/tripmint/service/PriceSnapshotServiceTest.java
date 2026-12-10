package com.tripmint.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tripmint.model.CabinClass;
import com.tripmint.model.PriceTrendResponse;
import com.tripmint.model.PriceVerdict;
import com.tripmint.repository.PriceSnapshotRepository;
import com.tripmint.repository.PriceSnapshotRepository.DailyPriceTrendRow;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PriceSnapshotServiceTest {

	private static final Instant FIXED_NOW = Instant.parse("2026-12-10T10:00:00Z");

	private PriceSnapshotRepository repository;
	private PriceSnapshotService service;

	@BeforeEach
	void setUp() {
		this.repository = mock(PriceSnapshotRepository.class);
		this.service = new PriceSnapshotService(repository, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
	}

	@Test
	void returnsInsufficientDataWhenNoHistoryExists() {
		when(repository.findDailyPriceTrends(eq("PAR"), eq("LIS"), eq("ECONOMY"), any()))
				.thenReturn(List.of());

		PriceTrendResponse trend = service.getPriceTrend("par", "lis", CabinClass.ECONOMY, new BigDecimal("150.00"), 30);

		assertThat(trend.origin()).isEqualTo("PAR");
		assertThat(trend.destination()).isEqualTo("LIS");
		assertThat(trend.sampleCount()).isZero();
		assertThat(trend.verdict()).isEqualTo(PriceVerdict.INSUFFICIENT_DATA);
		assertThat(trend.points()).isEmpty();
	}

	@Test
	void returnsInsufficientDataWhenSampleCountIsBelowThresholdEvenWithCurrentPrice() {
		when(repository.findDailyPriceTrends(eq("PAR"), eq("LIS"), eq("ECONOMY"), any()))
				.thenReturn(List.of(
						row("2026-12-08", "200.00", "200.00", null, "200.00", "200.00", "200.00", 2),
						row("2026-12-09", "200.00", "200.00", "0.00", "200.00", "200.00", "200.00", 2)));

		PriceTrendResponse trend = service.getPriceTrend("PAR", "LIS", CabinClass.ECONOMY, new BigDecimal("150.00"), 30);

		assertThat(trend.sampleCount()).isEqualTo(2);
		assertThat(trend.deltaPercent()).isEqualByComparingTo("-25.0");
		assertThat(trend.verdict()).isEqualTo(PriceVerdict.INSUFFICIENT_DATA);
	}

	@Test
	void classifiesGoodDealAtMinusTenPercentThresholdInclusively() {
		when(repository.findDailyPriceTrends(eq("PAR"), eq("LIS"), eq("ECONOMY"), any()))
				.thenReturn(sampleThreeDayRows("200.00"));

		PriceTrendResponse trend = service.getPriceTrend("PAR", "LIS", CabinClass.ECONOMY, new BigDecimal("180.00"), 30);

		assertThat(trend.deltaFromAvg()).isEqualByComparingTo("-20.00");
		assertThat(trend.deltaPercent()).isEqualByComparingTo("-10.0");
		assertThat(trend.verdict()).isEqualTo(PriceVerdict.GOOD_DEAL);
	}

	@Test
	void classifiesHighAtPlusTenPercentThresholdInclusively() {
		when(repository.findDailyPriceTrends(eq("PAR"), eq("LIS"), eq("ECONOMY"), any()))
				.thenReturn(sampleThreeDayRows("200.00"));

		PriceTrendResponse trend = service.getPriceTrend("PAR", "LIS", CabinClass.ECONOMY, new BigDecimal("220.00"), 30);

		assertThat(trend.deltaFromAvg()).isEqualByComparingTo("20.00");
		assertThat(trend.deltaPercent()).isEqualByComparingTo("10.0");
		assertThat(trend.verdict()).isEqualTo(PriceVerdict.HIGH);
	}

	@Test
	void classifiesFairBetweenThresholds() {
		when(repository.findDailyPriceTrends(eq("PAR"), eq("LIS"), eq("ECONOMY"), any()))
				.thenReturn(sampleThreeDayRows("200.00"));

		PriceTrendResponse trend = service.getPriceTrend("PAR", "LIS", CabinClass.ECONOMY, new BigDecimal("195.00"), 30);

		assertThat(trend.deltaPercent()).isEqualByComparingTo("-2.5");
		assertThat(trend.verdict()).isEqualTo(PriceVerdict.FAIR);
	}

	@Test
	void rejectsIdenticalOriginAndDestination() {
		assertThatThrownBy(() -> service.getPriceTrend("CDG", "cdg", CabinClass.ECONOMY, null, 30))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("different from origin");
	}

	private static List<DailyPriceTrendRow> sampleThreeDayRows(String avg) {
		return List.of(
				row("2026-12-07", "210.00", "210.00", null, avg, "190.00", "210.00", 3),
				row("2026-12-08", "200.00", "205.00", "-10.00", avg, "190.00", "210.00", 3),
				row("2026-12-09", "190.00", "200.00", "-10.00", avg, "190.00", "210.00", 3));
	}

	private static DailyPriceTrendRow row(
			String date,
			String dailyMin,
			String rolling7d,
			String deltaPrev,
			String avg,
			String min,
			String max,
			long count) {
		return new DailyPriceTrendRow() {
			@Override
			public LocalDate getSnapshotDate() {
				return LocalDate.parse(date);
			}

			@Override
			public BigDecimal getDailyMinPrice() {
				return new BigDecimal(dailyMin);
			}

			@Override
			public BigDecimal getRollingAvg7d() {
				return new BigDecimal(rolling7d);
			}

			@Override
			public BigDecimal getDeltaFromPrevious() {
				return deltaPrev == null ? null : new BigDecimal(deltaPrev);
			}

			@Override
			public BigDecimal getAvgWindow() {
				return new BigDecimal(avg);
			}

			@Override
			public BigDecimal getMinWindow() {
				return new BigDecimal(min);
			}

			@Override
			public BigDecimal getMaxWindow() {
				return new BigDecimal(max);
			}

			@Override
			public long getSampleCount() {
				return count;
			}
		};
	}
}
