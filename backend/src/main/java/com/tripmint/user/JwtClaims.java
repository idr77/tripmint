package com.tripmint.user;

import java.time.Instant;

public record JwtClaims(
		Long userId,
		String email,
		UserRole role,
		Instant issuedAt,
		Instant expiresAt) {
}
