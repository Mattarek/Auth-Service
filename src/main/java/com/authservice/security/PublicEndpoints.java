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
			"/api/v1/password-reset/confirmation",
			"/api/v1/password-expiry/confirmation"
	);

	public static final List<String> GET_PATHS = List.of(
			"/.well-known/jwks.json"
	);

	private PublicEndpoints() {
	}
}
