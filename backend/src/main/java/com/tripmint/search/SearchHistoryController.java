package com.tripmint.search;

import com.tripmint.user.AuthenticatedUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/search-history")
public class SearchHistoryController {

	private final SearchHistoryService searchHistoryService;

	public SearchHistoryController(SearchHistoryService searchHistoryService) {
		this.searchHistoryService = searchHistoryService;
	}

	@GetMapping
	public SearchHistoryResponse list(@AuthenticationPrincipal AuthenticatedUser principal) {
		return searchHistoryService.list(principal.id());
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(
			@AuthenticationPrincipal AuthenticatedUser principal,
			@PathVariable Long id) {
		searchHistoryService.delete(principal.id(), id);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping
	public ResponseEntity<Void> clearAll(@AuthenticationPrincipal AuthenticatedUser principal) {
		searchHistoryService.clearAll(principal.id());
		return ResponseEntity.noContent().build();
	}
}
