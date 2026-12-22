package com.authservice.passwordreset;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Password reset", description = "Forgotten password flow")
@RestController
@RequestMapping("/api/v1/password-reset")
@RequiredArgsConstructor
class PasswordResetController {
	private final PasswordResetService passwordResetService;

	@Operation(
			summary = "Request a password reset link",
			description = "Always returns 202, also for unknown emails, so the endpoint does not reveal which emails exist."
	)
	@ApiResponse(responseCode = "202", description = "Request accepted")
	@ApiResponse(responseCode = "400", description = "Invalid email (VALIDATION_FAILED)")
	@ApiResponse(responseCode = "429", description = "Too many requests from this client (RATE_LIMIT_EXCEEDED)")
	@PostMapping("/requests")
	@ResponseStatus(HttpStatus.ACCEPTED)
	void requestReset(@Valid @RequestBody final PasswordResetRequest request) {
		passwordResetService.requestReset(request.email());
	}

	@Operation(summary = "Set a new password with a reset token", description = "Consumes the token from the reset email.")
	@ApiResponse(responseCode = "204", description = "Password changed")
	@ApiResponse(responseCode = "400", description = "Token is unknown or already used, or the new password violates "
			+ "the policy (TOKEN_INVALID, VALIDATION_FAILED)")
	@ApiResponse(responseCode = "410", description = "Token has expired (TOKEN_EXPIRED)")
	@ApiResponse(responseCode = "429", description = "Too many requests from this client (RATE_LIMIT_EXCEEDED)")
	@PostMapping("/confirmation")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void confirmReset(@Valid @RequestBody final PasswordResetConfirmationRequest request) {
		passwordResetService.confirmReset(request.token(), request.newPassword());
	}
}
