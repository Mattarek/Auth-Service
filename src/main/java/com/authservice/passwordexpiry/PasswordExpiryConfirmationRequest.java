package com.authservice.passwordexpiry;

import jakarta.validation.constraints.NotBlank;

record PasswordExpiryConfirmationRequest(@NotBlank String token, @NotBlank String newPassword) {
	@Override
	public String toString() {
		return "PasswordExpiryConfirmationRequest[token=***, newPassword=***]";
	}
}
