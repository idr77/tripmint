package com.tripmint.alert;

import com.tripmint.user.AuthenticatedUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/saved-searches")
public class SavedSearchController {

	private final SavedSearchService savedSearchService;
	private final SavedSearchCheckService savedSearchCheckService;

	public SavedSearchController(
			SavedSearchService savedSearchService,
			SavedSearchCheckService savedSearchCheckService) {
		this.savedSearchService = savedSearchService;
		this.savedSearchCheckService = savedSearchCheckService;
	}

	@PostMapping
	public ResponseEntity<SavedSearchResponse> create(
			@AuthenticationPrincipal AuthenticatedUser principal,
			@Valid @RequestBody SavedSearchRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(savedSearchService.create(principal.id(), request));
	}

	@GetMapping
	public List<SavedSearchResponse> list(@AuthenticationPrincipal AuthenticatedUser principal) {
		return savedSearchService.list(principal.id());
	}

	@PatchMapping("/{id}")
	public SavedSearchResponse patch(
			@AuthenticationPrincipal AuthenticatedUser principal,
			@PathVariable Long id,
			@Valid @RequestBody SavedSearchPatchRequest request) {
		return savedSearchService.patch(principal.id(), id, request);
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> delete(
			@AuthenticationPrincipal AuthenticatedUser principal,
			@PathVariable Long id) {
		savedSearchService.delete(principal.id(), id);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id}/check")
	public SavedSearchCheckResponse checkNow(
			@AuthenticationPrincipal AuthenticatedUser principal,
			@PathVariable Long id) {
		return savedSearchCheckService.checkNow(principal.id(), id);
	}
}
