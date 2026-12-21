package com.authservice.passwordexpiry;

import com.authservice.notification.NotificationClient;
import com.authservice.notification.PasswordExpiryReminderNotification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
class PasswordExpiryReminderSender {
	private final NotificationClient notificationClient;

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onPasswordExpiryReminder(final PasswordExpiryReminderEvent event) {
		try {
			notificationClient.send(
					new PasswordExpiryReminderNotification(
							event.email(), event.expiresAt(), event.passwordChangeToken())
			);
		} catch (final RuntimeException ex) {
			log.error("Failed to send password expiry reminder for account {}", event.accountId(), ex);
		}
	}
}
