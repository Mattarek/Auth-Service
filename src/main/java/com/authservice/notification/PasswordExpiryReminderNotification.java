package com.authservice.notification;

import jakarta.annotation.Nullable;

import java.time.Instant;

public record PasswordExpiryReminderNotification(
		String email, Instant expiresAt, @Nullable String token
) implements Notification {
	@Override
	public String toString() {
		return "PasswordExpiryReminderNotification[email=" + email + ", expiresAt=" + expiresAt + ", token=" + (token == null ? "none" : "***") + "]";
	}
}
