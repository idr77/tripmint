package com.tripmint.model;

public record AuthenticatedUser(
		Long id,
		String email,
		UserRole role) {
}
