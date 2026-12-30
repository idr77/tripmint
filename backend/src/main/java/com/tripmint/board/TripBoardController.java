package com.tripmint.board;

import com.tripmint.user.AuthenticatedUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/boards")
public class TripBoardController {

	private final TripBoardService tripBoardService;

	public TripBoardController(TripBoardService tripBoardService) {
		this.tripBoardService = tripBoardService;
	}

	@GetMapping
	public List<TripBoardResponse> listBoards(@AuthenticationPrincipal AuthenticatedUser principal) {
		return tripBoardService.listBoards(principal.id());
	}

	@PostMapping
	public ResponseEntity<TripBoardResponse> createBoard(
			@AuthenticationPrincipal AuthenticatedUser principal,
			@Valid @RequestBody CreateBoardRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(tripBoardService.createBoard(principal.id(), request));
	}

	@PostMapping("/{boardId}/items")
	public ResponseEntity<TripBoardItemResponse> addItem(
			@AuthenticationPrincipal AuthenticatedUser principal,
			@PathVariable Long boardId,
			@Valid @RequestBody AddBoardItemRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(tripBoardService.addItem(principal.id(), boardId, request));
	}

	@DeleteMapping("/{boardId}/items/{itemId}")
	public ResponseEntity<Void> removeItem(
			@AuthenticationPrincipal AuthenticatedUser principal,
			@PathVariable Long boardId,
			@PathVariable Long itemId) {
		tripBoardService.removeItem(principal.id(), boardId, itemId);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{boardId}")
	public ResponseEntity<Void> deleteBoard(
			@AuthenticationPrincipal AuthenticatedUser principal,
			@PathVariable Long boardId) {
		tripBoardService.deleteBoard(principal.id(), boardId);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/public/{shareToken}")
	public TripBoardResponse getPublicBoard(@PathVariable String shareToken) {
		return tripBoardService.getPublicBoard(shareToken);
	}
}
