package com.tripmint.alert;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * An in-app price alert persisted in the {@code price_alerts} table (Flyway V5).
 * The {@code read} property maps to the {@code is_read} column (JSON contract uses {@code read}).
 * The alert carries denormalised route info needed to render the list without extra lookups,
 * except {@code label}/{@code origin}/{@code destination} which are joined from the saved search
 * at read time (see {@link AlertService}).
 */
@Entity
@Table(name = "price_alerts")
public class PriceAlert {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(name = "saved_search_id", nullable = false)
	private Long savedSearchId;

	@Column(name = "departure_date", nullable = false)
	private LocalDate departureDate;

	@Column(name = "return_date")
	private LocalDate returnDate;

	@Column(name = "target_price", nullable = false, precision = 10, scale = 2)
	private BigDecimal targetPrice;

	@Column(name = "observed_price", nullable = false, precision = 10, scale = 2)
	private BigDecimal observedPrice;

	@Column(name = "currency", nullable = false, length = 3)
	private String currency;

	@Column(name = "airline_name", length = 100)
	private String airlineName;

	@Column(name = "is_read", nullable = false)
	private boolean read;

	@Column(name = "triggered_at", nullable = false)
	private Instant triggeredAt;

	protected PriceAlert() {
	}

	public PriceAlert(
			Long userId,
			Long savedSearchId,
			LocalDate departureDate,
			LocalDate returnDate,
			BigDecimal targetPrice,
			BigDecimal observedPrice,
			String currency,
			String airlineName,
			boolean read,
			Instant triggeredAt) {
		this.userId = userId;
		this.savedSearchId = savedSearchId;
		this.departureDate = departureDate;
		this.returnDate = returnDate;
		this.targetPrice = targetPrice;
		this.observedPrice = observedPrice;
		this.currency = currency;
		this.airlineName = airlineName;
		this.read = read;
		this.triggeredAt = triggeredAt;
	}

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public Long getSavedSearchId() {
		return savedSearchId;
	}

	public LocalDate getDepartureDate() {
		return departureDate;
	}

	public LocalDate getReturnDate() {
		return returnDate;
	}

	public BigDecimal getTargetPrice() {
		return targetPrice;
	}

	public BigDecimal getObservedPrice() {
		return observedPrice;
	}

	public String getCurrency() {
		return currency;
	}

	public String getAirlineName() {
		return airlineName;
	}

	public boolean isRead() {
		return read;
	}

	public Instant getTriggeredAt() {
		return triggeredAt;
	}

	public void setRead(boolean read) {
		this.read = read;
	}
}
