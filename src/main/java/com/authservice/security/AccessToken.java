package com.authservice.security;

import java.time.Duration;
import java.time.Instant;

public record AccessToken(String value, Instant issuedAt, Instant expiresAt) {
	public long expiresInSeconds() {
		return Duration.between(issuedAt, expiresAt).toSeconds();
	}

	@Override
	public String toString() {
		return "AccessToken[value=***, issuedAt=" + issuedAt + ", expiresAt=" + expiresAt + "]";
	}
}