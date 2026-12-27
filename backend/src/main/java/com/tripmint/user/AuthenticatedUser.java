package com.tripmint.user;

public record AuthenticatedUser(
		Long id,
		String email,
		UserRole role) {
}
