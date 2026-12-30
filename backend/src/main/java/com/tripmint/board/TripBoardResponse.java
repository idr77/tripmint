package com.tripmint.board;

import java.time.Instant;
import java.util.List;

public record TripBoardResponse(
		Long id,
		String title,
		String shareToken,
		Instant createdAt,
		List<TripBoardItemResponse> items) {

	public static TripBoardResponse from(TripBoard board, List<TripBoardItem> items) {
		return new TripBoardResponse(
				board.getId(),
				board.getTitle(),
				board.getShareToken(),
				board.getCreatedAt(),
				items.stream().map(TripBoardItemResponse::from).toList());
	}
}
