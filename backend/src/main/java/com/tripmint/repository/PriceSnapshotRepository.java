package com.tripmint.repository;

import com.tripmint.model.PriceSnapshot;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PriceSnapshotRepository extends JpaRepository<PriceSnapshot, Long> {

	interface DailyPriceTrendRow {
		LocalDate getSnapshotDate();

		BigDecimal getDailyMinPrice();

		BigDecimal getRollingAvg7d();

		BigDecimal getDeltaFromPrevious();

		BigDecimal getAvgWindow();

		BigDecimal getMinWindow();

		BigDecimal getMaxWindow();

		long getSampleCount();
	}

	/**
	 * Aggregates daily cheapest prices over the requested window and computes
	 * 7-day rolling averages, day-over-day deltas (LAG), and overall window stats
	 * using standard SQL Window Functions compatible with PostgreSQL 18 and H2 PostgreSQL mode.
	 */
	@Query(value = """
			WITH daily_best AS (
			    SELECT
			        CAST(recorded_at AS DATE) AS snapshot_date,
			        MIN(price) AS daily_min_price
			    FROM price_snapshots
			    WHERE origin = :origin
			      AND destination = :destination
			      AND cabin_class = :cabinClass
			      AND recorded_at >= :since
			    GROUP BY CAST(recorded_at AS DATE)
			)
			SELECT
			    snapshot_date AS snapshotDate,
			    daily_min_price AS dailyMinPrice,
			    ROUND(AVG(daily_min_price) OVER (
			        ORDER BY snapshot_date
			        ROWS BETWEEN 6 PRECEDING AND CURRENT ROW
			    ), 2) AS rollingAvg7d,
			    daily_min_price - LAG(daily_min_price) OVER (
			        ORDER BY snapshot_date
			    ) AS deltaFromPrevious,
			    ROUND(AVG(daily_min_price) OVER (), 2) AS avgWindow,
			    MIN(daily_min_price) OVER () AS minWindow,
			    MAX(daily_min_price) OVER () AS maxWindow,
			    COUNT(*) OVER () AS sampleCount
			FROM daily_best
			ORDER BY snapshot_date ASC
			""", nativeQuery = true)
	List<DailyPriceTrendRow> findDailyPriceTrends(
			@Param("origin") String origin,
			@Param("destination") String destination,
			@Param("cabinClass") String cabinClass,
			@Param("since") Instant since);
}
