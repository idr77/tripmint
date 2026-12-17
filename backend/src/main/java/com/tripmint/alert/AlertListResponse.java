package com.tripmint.alert;

import java.util.List;

/** Response shape for {@code GET /api/v1/alerts} (PRD-F3 §3.4). */
public record AlertListResponse(
		long unreadCount,
		List<AlertResponse> alerts) {
}
