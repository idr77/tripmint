package com.tripmint.pricing;

import com.tripmint.common.CabinClass;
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
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "price_snapshots")
public class PriceSnapshot {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "origin", nullable = false, length = 3)
	private String origin;

	@Column(name = "destination", nullable = false, length = 3)
	private String destination;

	@Column(name = "departure_date", nullable = false)
	private LocalDate departureDate;

	@Column(name = "return_date")
	private LocalDate returnDate;

	@Enumerated(EnumType.STRING)
	@Column(name = "cabin_class", nullable = false, length = 20)
	private CabinClass cabinClass;

	@Column(name = "price", nullable = false, precision = 10, scale = 2)
	private BigDecimal price;

	@Column(name = "currency", nullable = false, length = 3)
	private String currency;

	@Column(name = "provider", nullable = false, length = 32)
	private String provider;

	@Enumerated(EnumType.STRING)
	@Column(name = "source", nullable = false, length = 16)
	private SnapshotSource source;

	@Column(name = "recorded_at", nullable = false)
	private Instant recordedAt;

	protected PriceSnapshot() {
	}

	public PriceSnapshot(
			String origin,
			String destination,
			LocalDate departureDate,
			LocalDate returnDate,
			CabinClass cabinClass,
			BigDecimal price,
			String currency,
			String provider,
			SnapshotSource source,
			Instant recordedAt) {
		this.origin = origin;
		this.destination = destination;
		this.departureDate = departureDate;
		this.returnDate = returnDate;
		this.cabinClass = cabinClass;
		this.price = price;
		this.currency = currency;
		this.provider = provider;
		this.source = source;
		this.recordedAt = recordedAt;
	}

	@PrePersist
	void ensureRecordedAt() {
		if (recordedAt == null) {
			recordedAt = Instant.now();
		}
	}

	public Long getId() {
		return id;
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

	public CabinClass getCabinClass() {
		return cabinClass;
	}

	public BigDecimal getPrice() {
		return price;
	}

	public String getCurrency() {
		return currency;
	}

	public String getProvider() {
		return provider;
	}

	public SnapshotSource getSource() {
		return source;
	}

	public Instant getRecordedAt() {
		return recordedAt;
	}
}
