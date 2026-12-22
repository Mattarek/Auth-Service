package com.authservice.auth;

import com.authservice.security.AccessToken;
import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
		@Schema(description = "JWT signed with RS256") String accessToken,
		@Schema(example = "Bearer") String tokenType,
		@Schema(description = "Seconds until the access token expires", example = "900") long expiresIn
) {
	private static final String BEARER = "Bearer";

	static LoginResponse from(final AccessToken token) {
		return new LoginResponse(token.value(), BEARER, token.expiresInSeconds());
	}

	@Override
	public String toString() {
		return "LoginResponse[accessToken=***, tokenType=" + tokenType + ", expiresIn=" + expiresIn + "]";
	}
}
