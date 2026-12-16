package com.tripmint.model;

import java.time.Instant;

public record UserProfileResponse(
		Long id,
		String email,
		String displayName,
		UserRole role,
		Instant createdAt) {

	public static UserProfileResponse from(AppUser user) {
		return new UserProfileResponse(
				user.getId(),
				user.getEmail(),
				user.getDisplayName(),
				user.getRole(),
				user.getCreatedAt());
	}
}
