package com.tripmint.board;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateBoardRequest(
		@NotBlank(message = "Title is required")
		@Size(max = 120, message = "Title must be at most 120 characters")
		String title) {

	public CreateBoardRequest {
		title = title == null ? null : title.trim();
	}
}
