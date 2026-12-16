package com.authservice.passwordreset;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/password-reset")
@RequiredArgsConstructor
class PasswordResetController {
	private final PasswordResetService passwordResetService;

	@PostMapping("/requests")
	@ResponseStatus(HttpStatus.ACCEPTED)
	void requestReset(@Valid @RequestBody final PasswordResetRequest request) {
		passwordResetService.requestReset(request.email());
	}

	@PostMapping("/confirmation")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void confirmReset(@Valid @RequestBody final PasswordResetConfirmationRequest request) {
		passwordResetService.confirmReset(request.token(), request.newPassword());
	}
}