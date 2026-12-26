package com.authservice.notification;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NotificationMetrics {
	static final String FAILURES = "auth.notifications.failures";
	static final String TYPE_TAG = "type";

	private final MeterRegistry meterRegistry;

	// sealed interface: a new Notification type does not compile until it gets its own tag value here
	private static String typeOf(final Notification notification) {
		return switch (notification) {
			case ActivationLinkNotification _ -> "activation_link";
			case PasswordResetLinkNotification _ -> "password_reset_link";
			case PasswordChangedNotification _ -> "password_changed";
			case PasswordExpiryReminderNotification _ -> "password_expiry_reminder";
		};
	}

	public void recordFailure(final Notification notification) {
		Counter.builder(FAILURES)
				.description("Notifications that could not be sent, by type")
				.tag(TYPE_TAG, typeOf(notification))
				.register(meterRegistry)
				.increment();
	}
}
