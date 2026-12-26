package com.authservice.account;

import com.authservice.notification.ActivationLinkNotification;
import com.authservice.notification.Notification;
import com.authservice.notification.NotificationClient;
import com.authservice.notification.NotificationMetrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
class ActivationLinkSender {
	private final NotificationClient notificationClient;
	private final NotificationMetrics notificationMetrics;

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onActivationTokenIssued(final ActivationTokenIssuedEvent event) {
		final Notification notification = new ActivationLinkNotification(event.email(), event.activationToken());
		try {
			notificationClient.send(notification);
		} catch (final RuntimeException ex) {
			notificationMetrics.recordFailure(notification);
			log.error("Failed to send activation link for account {}", event.accountId(), ex);
		}
	}
}
