package com.authservice.account;

import com.authservice.notification.NotificationClient;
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

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onPasswordChanged(final PasswordChangedEvent event) {
		try {
			notificationClient.send(new PasswordChangedNotification(event.email()));
		} catch (final RuntimeException ex) {
			log.error("Failed to send password change notice for account {}", event.accountId(), ex);
		}
	}
}
