package com.authservice.account;

import com.authservice.common.config.OpenApiConfig;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Tag(name = "Accounts", description = "Registration, activation and password change")
@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
class AccountController {
	private final RegistrationService registrationService;
	private final ActivationService activationService;
	private final PasswordChangeService passwordChangeService;

	@Operation(
			summary = "Register a new account",
			description = "Creates an account in PENDING_ACTIVATION status and sends an activation link by email."
	)
	@ApiResponse(responseCode = "201", description = "Account created")
	@ApiResponse(responseCode = "400", description = "Invalid email or password violates the policy (VALIDATION_FAILED)")
	@ApiResponse(responseCode = "409", description = "Email is already registered (EMAIL_ALREADY_TAKEN)")
	@ApiResponse(responseCode = "429", description = "Too many requests from this client (RATE_LIMIT_EXCEEDED)")
	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	AccountResponse register(@Valid @RequestBody final RegisterAccountRequest request) {
		return AccountResponse.from(registrationService.register(request.email(), request.password()));
	}

	@Operation(
			summary = "Change own password",
			description = "Requires the current password. Access tokens issued before the change stop working."
	)
	@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
	@ApiResponse(responseCode = "204", description = "Password changed")
	@ApiResponse(responseCode = "400", description = "Validation failed or current password is wrong "
			+ "(VALIDATION_FAILED, CURRENT_PASSWORD_INCORRECT)")
	@ApiResponse(responseCode = "401", description = "Missing, invalid or revoked access token (AUTHENTICATION_REQUIRED)")
	@PutMapping("/me/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void changePassword(
			@Parameter(hidden = true) @AuthenticationPrincipal final Jwt jwt,
			@Valid @RequestBody final ChangePasswordRequest request
	) {
		passwordChangeService.changePassword(
				UUID.fromString(jwt.getSubject()),
				request.currentPassword(),
				request.newPassword()
		);
	}

	@Operation(summary = "Activate an account", description = "Consumes the one-time token from the activation email.")
	@ApiResponse(responseCode = "204", description = "Account activated")
	@ApiResponse(responseCode = "400", description = "Token is unknown or already used (TOKEN_INVALID)")
	@ApiResponse(responseCode = "410", description = "Token has expired (TOKEN_EXPIRED)")
	@ApiResponse(responseCode = "429", description = "Too many requests from this client (RATE_LIMIT_EXCEEDED)")
	@PostMapping("/activation")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void activate(@Valid @RequestBody final ActivateAccountRequest request) {
		activationService.activate(request.token());
	}

	@Operation(
			summary = "Resend the activation link",
			description = "Always returns 202, also for unknown emails, so the endpoint does not reveal which emails exist."
	)
	@ApiResponse(responseCode = "202", description = "Request accepted")
	@ApiResponse(responseCode = "400", description = "Invalid email (VALIDATION_FAILED)")
	@ApiResponse(responseCode = "429", description = "Too many requests from this client (RATE_LIMIT_EXCEEDED)")
	@PostMapping("/activation/resend")
	@ResponseStatus(HttpStatus.ACCEPTED)
	void resendActivationLink(@Valid @RequestBody final ResendActivationRequest request) {
		activationService.resendActivationLink(request.email());
	}
}
