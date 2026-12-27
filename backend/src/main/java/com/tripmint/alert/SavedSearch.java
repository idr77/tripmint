package com.tripmint.alert;

import com.tripmint.common.CabinClass;
import com.tripmint.search.SearchMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * A user's favourite search, persisted in the {@code saved_searches} table (Flyway V5).
 * Maps a {@code user_id} and the flattened search criteria (fixed or flexible) rather than
 * an object relationship, keeping the persistence model simple and matching the existing
 * {@code com.tripmint.user.AppUser} / {@code com.tripmint.pricing.PriceSnapshot} style.
 */
@Entity
@Table(name = "saved_searches")
public class SavedSearch {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(name = "label", nullable = false, length = 100)
	private String label;

	@Enumerated(EnumType.STRING)
	@Column(name = "search_mode", nullable = false, length = 16)
	private SearchMode searchMode;

	@Column(name = "origin", nullable = false, length = 3)
	private String origin;

	@Column(name = "destination", nullable = false, length = 3)
	private String destination;

	@Column(name = "departure_date")
	private LocalDate departureDate;

	@Column(name = "return_date")
	private LocalDate returnDate;

	@Column(name = "window_start_date")
	private LocalDate windowStartDate;

	@Column(name = "window_end_date")
	private LocalDate windowEndDate;

	@Column(name = "stay_duration_days")
	private Integer stayDurationDays;

	@Column(name = "passengers", nullable = false)
	private int passengers = 1;

	@Enumerated(EnumType.STRING)
	@Column(name = "cabin_class", nullable = false, length = 20)
	private CabinClass cabinClass = CabinClass.ECONOMY;

	@Column(name = "max_stops")
	private Integer maxStops;

	@Column(name = "target_price", precision = 10, scale = 2)
	private BigDecimal targetPrice;

	@Column(name = "active", nullable = false)
	private boolean active = true;

	@Column(name = "last_checked_price", precision = 10, scale = 2)
	private BigDecimal lastCheckedPrice;

	@Column(name = "last_checked_at")
	private Instant lastCheckedAt;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected SavedSearch() {
	}

	public SavedSearch(
			Long userId,
			String label,
			SearchMode searchMode,
			String origin,
			String destination,
			LocalDate departureDate,
			LocalDate returnDate,
			LocalDate windowStartDate,
			LocalDate windowEndDate,
			Integer stayDurationDays,
			int passengers,
			CabinClass cabinClass,
			Integer maxStops,
			BigDecimal targetPrice,
			Instant createdAt) {
		this.userId = userId;
		this.label = label;
		this.searchMode = searchMode;
		this.origin = origin;
		this.destination = destination;
		this.departureDate = departureDate;
		this.returnDate = returnDate;
		this.windowStartDate = windowStartDate;
		this.windowEndDate = windowEndDate;
		this.stayDurationDays = stayDurationDays;
		this.passengers = passengers;
		this.cabinClass = cabinClass;
		this.maxStops = maxStops;
		this.targetPrice = targetPrice;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public String getLabel() {
		return label;
	}

	public SearchMode getSearchMode() {
		return searchMode;
	}

	public String getOrigin() {
		return origin;
	}

	public String getDestination() {
		return destination;
	}

	public LocalDate getDepartureDate() {
		return departureDate;
	}

	public LocalDate getReturnDate() {
		return returnDate;
	}

	public LocalDate getWindowStartDate() {
		return windowStartDate;
	}

	public LocalDate getWindowEndDate() {
		return windowEndDate;
	}

	public Integer getStayDurationDays() {
		return stayDurationDays;
	}

	public int getPassengers() {
		return passengers;
	}

	public CabinClass getCabinClass() {
		return cabinClass;
	}

	public Integer getMaxStops() {
		return maxStops;
	}

	public BigDecimal getTargetPrice() {
		return targetPrice;
	}

	public boolean isActive() {
		return active;
	}

	public BigDecimal getLastCheckedPrice() {
		return lastCheckedPrice;
	}

	public Instant getLastCheckedAt() {
		return lastCheckedAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setLabel(String label) {
		this.label = label;
	}

	public void setTargetPrice(BigDecimal targetPrice) {
		this.targetPrice = targetPrice;
	}

	public void setActive(boolean active) {
		this.active = active;
	}

	public void setLastCheckedPrice(BigDecimal lastCheckedPrice) {
		this.lastCheckedPrice = lastCheckedPrice;
	}

	public void setLastCheckedAt(Instant lastCheckedAt) {
		this.lastCheckedAt = lastCheckedAt;
	}
}
