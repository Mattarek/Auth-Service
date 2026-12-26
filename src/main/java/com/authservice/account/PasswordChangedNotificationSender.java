package com.authservice.account;

import com.authservice.notification.Notification;
import com.authservice.notification.NotificationClient;
import com.authservice.notification.NotificationMetrics;
import com.authservice.notification.PasswordChangedNotification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class PasswordChangedNotificationSender {
	private final NotificationClient notificationClient;
	private final NotificationMetrics notificationMetrics;

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onPasswordChanged(final PasswordChangedEvent event) {
		final Notification notification = new PasswordChangedNotification(event.email());
		try {
			notificationClient.send(notification);
		} catch (final RuntimeException ex) {
			notificationMetrics.recordFailure(notification);
			log.error("Failed to send password change notice for account {}", event.accountId(), ex);
		}
	}
}
