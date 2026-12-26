package com.authservice.security;

import java.util.List;

public final class PublicEndpoints {
	public static final List<String> POST_PATHS = List.of(
			"/api/v1/accounts",
			"/api/v1/accounts/activation",
			"/api/v1/accounts/activation/resend",
			"/api/v1/auth/login",
			"/api/v1/password-reset/requests",
			"/api/v1/password-reset/confirmation",
			"/api/v1/password-expiry/confirmation"
	);

	public static final List<String> GET_PATHS = List.of(
			"/.well-known/jwks.json"
	);

	// reachable only when springdoc is enabled (dev); in prod springdoc is off and these paths return 404
	public static final List<String> DOCUMENTATION_PATHS = List.of(
			"/v3/api-docs/**",
			"/swagger-ui/**",
			"/swagger-ui.html"
	);

	private PublicEndpoints() {
	}
}
