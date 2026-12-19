package com.authservice.common.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
	VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Validation failed"),
	MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Malformed request"),
	RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed"),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error"),
	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported media type"),
	EMAIL_ALREADY_TAKEN(HttpStatus.CONFLICT, "Email already taken"),
	TOKEN_INVALID(HttpStatus.BAD_REQUEST, "Token is invalid"),
	TOKEN_EXPIRED(HttpStatus.GONE, "Token has expired"),
	INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid email or password"),
	ACCOUNT_NOT_ACTIVATED(HttpStatus.FORBIDDEN, "Account is not activated"),
	ACCOUNT_LOCKED(HttpStatus.FORBIDDEN, "Account is temporarily locked"),
	CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "Resource was modified concurrently"),
	AUTHENTICATION_REQUIRED(HttpStatus.UNAUTHORIZED, "Authentication required"),
	ACCESS_DENIED(HttpStatus.FORBIDDEN, "Access denied"),
	CURRENT_PASSWORD_INCORRECT(HttpStatus.BAD_REQUEST, "Current password is incorrect"),
	RATE_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "Too many requests"),
	PASSWORD_EXPIRED(HttpStatus.FORBIDDEN, "Password has expired");

	private final HttpStatus status;
	private final String title;
}
