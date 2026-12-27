package com.tripmint.alert;

import com.tripmint.user.AuthenticatedUser;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/alerts")
public class AlertController {

	private final AlertService alertService;

	public AlertController(AlertService alertService) {
		this.alertService = alertService;
	}

	@GetMapping
	public AlertListResponse list(
			@AuthenticationPrincipal AuthenticatedUser principal,
			@RequestParam(defaultValue = "false") boolean unreadOnly) {
		return alertService.list(principal.id(), unreadOnly);
	}

	@PatchMapping("/{id}/read")
	public AlertResponse markRead(
			@AuthenticationPrincipal AuthenticatedUser principal,
			@PathVariable Long id) {
		return alertService.markRead(principal.id(), id);
	}

	@PatchMapping("/read-all")
	public ResponseEntity<Void> markAllRead(@AuthenticationPrincipal AuthenticatedUser principal) {
		alertService.markAllRead(principal.id());
		return ResponseEntity.noContent().build();
	}
}
