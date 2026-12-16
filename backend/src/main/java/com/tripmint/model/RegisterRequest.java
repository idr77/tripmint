package com.tripmint.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank(message = "must not be blank")
		@Email(message = "must be a valid email address")
		@Size(max = 255, message = "must be at most 255 characters")
		String email,

		@NotBlank(message = "must not be blank")
		@Size(min = 8, max = 128, message = "must be between 8 and 128 characters")
		String password,

		@NotBlank(message = "must not be blank")
		@Size(max = 80, message = "must be at most 80 characters")
		String displayName) {
}
