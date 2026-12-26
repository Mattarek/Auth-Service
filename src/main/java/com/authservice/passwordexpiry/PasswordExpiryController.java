package com.authservice.passwordexpiry;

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

@Tag(name = "Password expiry", description = "Changing a password that is about to expire")
@RestController
@RequestMapping("/api/v1/password-expiry")
@RequiredArgsConstructor
class PasswordExpiryController {
	private final PasswordExpiryService passwordExpiryService;

	@Operation(
			summary = "Set a new password with an expiry reminder token",
			description = "Consumes the token from a reminder email. The token is valid until the password expires."
	)
	@ApiResponse(responseCode = "204", description = "Password changed")
	@ApiResponse(responseCode = "400", description = "Token is unknown or already used, or the new password violates "
			+ "the policy (TOKEN_INVALID, VALIDATION_FAILED)")
	@ApiResponse(responseCode = "410", description = "Token has expired (TOKEN_EXPIRED)")
	@ApiResponse(responseCode = "429", description = "Too many requests from this client (RATE_LIMIT_EXCEEDED)")
	@PostMapping("/confirmation")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void confirmPasswordChange(@Valid @RequestBody final PasswordExpiryConfirmationRequest request) {
		passwordExpiryService.confirmPasswordChange(request.token(), request.newPassword());
	}
}
