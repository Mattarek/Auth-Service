package com.authservice.notification;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationMetricsTest {
	private static final String EMAIL = "jan@example.com";

	private MeterRegistry meterRegistry;
	private NotificationMetrics notificationMetrics;

	@BeforeEach
	void setUp() {
		meterRegistry = new SimpleMeterRegistry();
		notificationMetrics = new NotificationMetrics(meterRegistry);
	}

	@Test
	void shouldCountFailureUnderOwnType_whenEachNotificationTypeFails() {
		// given
		final Instant expiresAt = Instant.parse("2027-01-01T00:00:00Z");

		// when
		notificationMetrics.recordFailure(new ActivationLinkNotification(EMAIL, "token"));
		notificationMetrics.recordFailure(new PasswordResetLinkNotification(EMAIL, "token"));
		notificationMetrics.recordFailure(new PasswordChangedNotification(EMAIL));
		notificationMetrics.recordFailure(new PasswordExpiryReminderNotification(EMAIL, expiresAt, null));
		notificationMetrics.recordFailure(new PasswordChangedNotification(EMAIL));

		// then
		assertThat(failures("activation_link")).isEqualTo(1.0);
		assertThat(failures("password_reset_link")).isEqualTo(1.0);
		assertThat(failures("password_changed")).isEqualTo(2.0);
		assertThat(failures("password_expiry_reminder")).isEqualTo(1.0);
	}

	private double failures(final String type) {
		return meterRegistry.get(NotificationMetrics.FAILURES).tag(NotificationMetrics.TYPE_TAG, type).counter().count();
	}
}
