package com.tripmint.board;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * A user's shareable trip comparison board, persisted in {@code trip_boards} (Flyway V7).
 * Uses a flat {@code user_id} reference matching {@code com.tripmint.alert.SavedSearch}.
 */
@Entity
@Table(name = "trip_boards")
public class TripBoard {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "user_id", nullable = false)
	private Long userId;

	@Column(name = "title", nullable = false, length = 120)
	private String title;

	@Column(name = "share_token", nullable = false, unique = true, length = 64)
	private String shareToken;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	protected TripBoard() {
	}

	public TripBoard(Long userId, String title, String shareToken, Instant createdAt) {
		this.userId = userId;
		this.title = title;
		this.shareToken = shareToken;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public String getTitle() {
		return title;
	}

	public String getShareToken() {
		return shareToken;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
