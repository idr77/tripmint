package com.tripmint.model;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
		@NotBlank(message = "must not be blank")
		String email,

		@NotBlank(message = "must not be blank")
		String password) {
}
