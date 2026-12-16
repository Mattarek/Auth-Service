package com.authservice.passwordreset;

import jakarta.validation.constraints.NotBlank;

public record PasswordResetConfirmationRequest(
		@NotBlank String token,
		@NotBlank String newPassword
) {
	@Override
	public String toString() {
		return "PasswordResetConfirmationRequest[token=***, newPassword=***]";
	}
}
