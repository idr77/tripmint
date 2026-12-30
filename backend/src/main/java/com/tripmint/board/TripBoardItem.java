package com.tripmint.board;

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
 * Snapshot of a travel scenario pinned to a {@link TripBoard} (Flyway V7).
 */
@Entity
@Table(name = "trip_board_items")
public class TripBoardItem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "board_id", nullable = false)
	private Long boardId;

	@Column(name = "label", nullable = false, length = 160)
	private String label;

	@Column(name = "mode", nullable = false, length = 16)
	private String mode;

	@Column(name = "origin", nullable = false, length = 3)
	private String origin;

	@Column(name = "destination", nullable = false, length = 3)
	private String destination;

	@Column(name = "departure_date", nullable = false)
	private LocalDate departureDate;

	@Column(name = "return_date")
	private LocalDate returnDate;

	@Column(name = "carrier_name", nullable = false, length = 120)
	private String carrierName;

	@Column(name = "total_price", nullable = false, precision = 10, scale = 2)
	private BigDecimal totalPrice;

	@Column(name = "currency", nullable = false, length = 3)
	private String currency = "EUR";

	@Column(name = "duration_minutes", nullable = false)
	private int durationMinutes;

	@Column(name = "stops", nullable = false)
	private int stops;

	@Column(name = "co2_kg", precision = 10, scale = 1)
	private BigDecimal co2Kg;

	@Column(name = "booking_url", length = 512)
	private String bookingUrl;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected TripBoardItem() {
	}

	public TripBoardItem(
			Long boardId,
			String label,
			String mode,
			String origin,
			String destination,
			LocalDate departureDate,
			LocalDate returnDate,
			String carrierName,
			BigDecimal totalPrice,
			String currency,
			int durationMinutes,
			int stops,
			BigDecimal co2Kg,
			String bookingUrl,
			Instant createdAt) {
		this.boardId = boardId;
		this.label = label;
		this.mode = mode;
		this.origin = origin;
		this.destination = destination;
		this.departureDate = departureDate;
		this.returnDate = returnDate;
		this.carrierName = carrierName;
		this.totalPrice = totalPrice;
		this.currency = currency;
		this.durationMinutes = durationMinutes;
		this.stops = stops;
		this.co2Kg = co2Kg;
		this.bookingUrl = bookingUrl;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public Long getBoardId() {
		return boardId;
	}

	public String getLabel() {
		return label;
	}

	public String getMode() {
		return mode;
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

	public String getCarrierName() {
		return carrierName;
	}

	public BigDecimal getTotalPrice() {
		return totalPrice;
	}

	public String getCurrency() {
		return currency;
	}

	public int getDurationMinutes() {
		return durationMinutes;
	}

	public int getStops() {
		return stops;
	}

	public BigDecimal getCo2Kg() {
		return co2Kg;
	}

	public String getBookingUrl() {
		return bookingUrl;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
