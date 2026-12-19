package com.tripmint.search;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "search_logs")
public class SearchLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "origin_code", nullable = false, length = 10)
	private String originCode;

	@Column(name = "destination_code", length = 10)
	private String destinationCode;

	@Column(name = "max_budget", precision = 10, scale = 2)
	private BigDecimal maxBudget;

	@Column(name = "departure_date")
	private LocalDate departureDate;

	@Column(name = "return_date")
	private LocalDate returnDate;

	@Column(name = "passengers", nullable = false)
	private int passengers = 1;

	@Column(name = "results_count", nullable = false)
	private int resultsCount = 0;

	@Column(name = "provider", nullable = false, length = 32)
	private String provider = "stub";

	@Enumerated(EnumType.STRING)
	@Column(name = "search_mode", nullable = false, length = 16)
	private SearchMode searchMode = SearchMode.FIXED;

	@Column(name = "stay_duration_days")
	private Integer stayDurationDays;

	@Column(name = "cheapest_price", precision = 10, scale = 2)
	private BigDecimal cheapestPrice;

	@Column(name = "created_at", nullable = false)
	private OffsetDateTime createdAt;

	protected SearchLog() {
	}

	public SearchLog(String originCode, String destinationCode, BigDecimal maxBudget) {
		this(originCode, destinationCode, null, null, 1, maxBudget, 0, "stub", SearchMode.FIXED, null, null);
	}

	public SearchLog(
			String originCode,
			String destinationCode,
			LocalDate departureDate,
			LocalDate returnDate,
			int passengers,
			BigDecimal maxBudget,
			int resultsCount,
			String provider) {
		this(
				originCode,
				destinationCode,
				departureDate,
				returnDate,
				passengers,
				maxBudget,
				resultsCount,
				provider,
				SearchMode.FIXED,
				null,
				null);
	}

	public SearchLog(
			String originCode,
			String destinationCode,
			LocalDate departureDate,
			LocalDate returnDate,
			int passengers,
			BigDecimal maxBudget,
			int resultsCount,
			String provider,
			SearchMode searchMode,
			Integer stayDurationDays,
			BigDecimal cheapestPrice) {
		this.originCode = originCode;
		this.destinationCode = destinationCode;
		this.departureDate = departureDate;
		this.returnDate = returnDate;
		this.passengers = passengers;
		this.maxBudget = maxBudget;
		this.resultsCount = resultsCount;
		this.provider = provider;
		this.searchMode = searchMode == null ? SearchMode.FIXED : searchMode;
		this.stayDurationDays = stayDurationDays;
		this.cheapestPrice = cheapestPrice;
	}

	@PrePersist
	void prePersist() {
		if (this.createdAt == null) {
			this.createdAt = OffsetDateTime.now(ZoneOffset.UTC);
		}
		if (this.searchMode == null) {
			this.searchMode = SearchMode.FIXED;
		}
	}

	public Long getId() {
		return id;
	}

	public String getOriginCode() {
		return originCode;
	}

	public String getDestinationCode() {
		return destinationCode;
	}

	public BigDecimal getMaxBudget() {
		return maxBudget;
	}

	public LocalDate getDepartureDate() {
		return departureDate;
	}

	public LocalDate getReturnDate() {
		return returnDate;
	}

	public int getPassengers() {
		return passengers;
	}

	public int getResultsCount() {
		return resultsCount;
	}

	public String getProvider() {
		return provider;
	}

	public SearchMode getSearchMode() {
		return searchMode;
	}

	public Integer getStayDurationDays() {
		return stayDurationDays;
	}

	public BigDecimal getCheapestPrice() {
		return cheapestPrice;
	}

	public OffsetDateTime getCreatedAt() {
		return createdAt;
	}
}
