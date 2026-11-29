package com.authservice.auth;

import com.authservice.security.AccessToken;

public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
	private static final String BEARER = "Bearer";

	static LoginResponse from(final AccessToken token) {
		return new LoginResponse(token.value(), BEARER, token.expiresInSeconds());
	}

	@Override
	public String toString() {
		return "LoginResponse[accessToken=***, tokenType=" + tokenType + ", expiresIn=" + expiresIn + "]";
	}
}
