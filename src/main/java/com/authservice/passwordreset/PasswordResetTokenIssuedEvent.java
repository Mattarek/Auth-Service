package com.authservice.passwordreset;

import java.util.UUID;

public record PasswordResetTokenIssuedEvent(UUID accountId, String email, String resetToken) {
	@Override
	public String toString() {
		return "PasswordResetTokenIssuedEvent[accountId=" + accountId + ", email=" + email + ", resetToken=***]";
	}
}