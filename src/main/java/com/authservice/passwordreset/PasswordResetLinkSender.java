package com.authservice.passwordreset;

import com.authservice.notification.Notification;
import com.authservice.notification.NotificationClient;
import com.authservice.notification.NotificationMetrics;
import com.authservice.notification.PasswordResetLinkNotification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class PasswordResetLinkSender {
	private final NotificationClient notificationClient;
	private final NotificationMetrics notificationMetrics;

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onPasswordResetTokenIssued(final PasswordResetTokenIssuedEvent event) {
		final Notification notification = new PasswordResetLinkNotification(event.email(), event.resetToken());
		try {
			notificationClient.send(notification);
		} catch (final RuntimeException ex) {
			notificationMetrics.recordFailure(notification);
			log.error("Failed to send password reset link for account {}", event.accountId(), ex);
		}
	}
}
