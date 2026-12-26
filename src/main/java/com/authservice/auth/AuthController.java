package com.authservice.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Authentication", description = "Login and access tokens")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
class AuthController {
	private final LoginService loginService;

	@Operation(
			summary = "Log in",
			description = "Returns a JWT access token signed with RS256. Send it as 'Authorization: Bearer <token>'."
	)
	@ApiResponse(responseCode = "200", description = "Logged in")
	@ApiResponse(responseCode = "400", description = "Invalid request body (VALIDATION_FAILED)")
	@ApiResponse(responseCode = "401", description = "Wrong email or password (INVALID_CREDENTIALS)")
	@ApiResponse(responseCode = "403", description = "Account not activated, temporarily locked or password expired "
			+ "(ACCOUNT_NOT_ACTIVATED, ACCOUNT_LOCKED, PASSWORD_EXPIRED)")
	@ApiResponse(responseCode = "429", description = "Too many requests from this client (RATE_LIMIT_EXCEEDED)")
	@PostMapping("/login")
	LoginResponse login(@Valid @RequestBody final LoginRequest request) {
		return LoginResponse.from(loginService.login(request.email(), request.password()));
	}
}
