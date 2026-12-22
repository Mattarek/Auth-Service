package com.authservice.passwordreset;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record PasswordResetConfirmationRequest(
		@Schema(description = "One-time token from the email link", example = "q8Zk3T0v6xYw1cR9mN2bL5hJ7pD4sF0a")
		@NotBlank String token,
		@Schema(description = "Checked against the password policy", example = "batterystaple2")
		@NotBlank String newPassword
) {
	@Override
	public String toString() {
		return "PasswordResetConfirmationRequest[token=***, newPassword=***]";
	}
}
