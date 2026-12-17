package com.tripmint.common;

/**
 * Thrown when a resource does not exist or does not belong to the authenticated user.
 * Translated into a {@code 404 Not Found} {@link ApiError} by {@link GlobalExceptionHandler},
 * using the same message/shape as a genuinely unknown resource so the existence of another
 * user's data is never disclosed (PRD-F3 §2 « Cas limites & Sécurité »).
 */
public class NotFoundException extends RuntimeException {

	public NotFoundException(String message) {
		super(message);
	}
}
