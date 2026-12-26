package com.authservice.passwordexpiry;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
class PasswordExpiryReminderJob {
	private final PasswordExpiryService passwordExpiryService;

	@Scheduled(cron = "${auth.password-expiry.reminder-cron}")
	void sendReminders() {
		final int sent = passwordExpiryService.sendDueReminders();
		log.info("Sent {} password expiry reminders", sent);
	}
}