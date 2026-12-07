package com.authservice.passwordreset;

import com.authservice.notification.NotificationClient;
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

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void onPasswordResetTokenIssued(final PasswordResetTokenIssuedEvent event) {
		try {
			notificationClient.send(new PasswordResetLinkNotification(event.email(), event.resetToken()));
		} catch (final RuntimeException ex) {
			log.error("Failed to send password reset link for account {}", event.accountId(), ex);
		}
	}
}
