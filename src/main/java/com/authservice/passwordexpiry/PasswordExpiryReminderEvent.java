package com.authservice.passwordexpiry;

import jakarta.annotation.Nullable;

import java.time.Instant;
import java.util.UUID;

record PasswordExpiryReminderEvent(UUID accountId, String email, Instant expiresAt, @Nullable String passwordChangeToken
) {

	@Override
	public String toString() {
		return "PasswordExpiryReminderEvent[accountId=" + accountId + ", email=" + email + ", expiresAt=" + expiresAt + ", passwordChangeToken=" + (passwordChangeToken == null ? "none" : "***") + "]";
	}
}
