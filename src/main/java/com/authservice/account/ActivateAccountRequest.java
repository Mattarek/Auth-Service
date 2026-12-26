package com.authservice.account;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ActivateAccountRequest(
		@Schema(description = "One-time token from the email link", example = "q8Zk3T0v6xYw1cR9mN2bL5hJ7pD4sF0a")
		@NotBlank String token
) {
	@Override
	public String toString() {
		return "ActivateAccountRequest[token=***]";
	}
}
