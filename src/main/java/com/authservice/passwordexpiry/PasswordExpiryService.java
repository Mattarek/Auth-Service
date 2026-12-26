package com.authservice.passwordexpiry;

import com.authservice.account.Account;
import com.authservice.account.AccountRepository;
import com.authservice.account.AccountStatus;
import com.authservice.account.PasswordChangeService;
import com.authservice.account.PasswordChangeType;
import com.authservice.account.PasswordExpiryProperties;
import com.authservice.token.OneTimeToken;
import com.authservice.token.OneTimeTokenService;
import com.authservice.token.TokenPurpose;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;

@Service
@RequiredArgsConstructor
public class PasswordExpiryService {
	private final AccountRepository accountRepository;
	private final OneTimeTokenService oneTimeTokenService;
	private final PasswordChangeService passwordChangeService;
	private final PasswordExpiryProperties passwordExpiryProperties;
	private final ApplicationEventPublisher applicationEventPublisher;
	private final Clock clock;

	@Transactional
	public int sendDueReminders() {
		final Instant now = Instant.now(clock);
		final Duration maxAge = passwordExpiryProperties.maxAge();
		final int widestReminderDays = Collections.max(passwordExpiryProperties.reminderDays());

		final Instant changedFrom = now.minus(maxAge);
		final Instant changedTo = changedFrom.plus(Duration.ofDays(widestReminderDays));
		final List<Account> candidates = accountRepository
				.findAllByStatusAndPasswordChangedAtBetween(AccountStatus.ACTIVE, changedFrom, changedTo);
		int sent = 0;
		for (final Account account : candidates) {
			final OptionalInt dueReminder = account.dueExpiryReminder(now, maxAge, passwordExpiryProperties.reminderDays());
			if (dueReminder.isPresent()) {
				sendReminder(account, dueReminder.getAsInt(), now);
				sent++;
			}
		}
		return sent;
	}

	@Transactional
	public void confirmPasswordChange(final String rawToken, final String newPassword) {
		final OneTimeToken token = oneTimeTokenService.consume(rawToken, TokenPurpose.PASSWORD_EXPIRY, Instant.now(clock));
		passwordChangeService.applyNewPassword(token.getAccount(), newPassword, PasswordChangeType.EXPIRY);
	}

	private void sendReminder(final Account account, final int reminderDays, final Instant now) {
		final Instant expiresAt = account.passwordExpiresAt(passwordExpiryProperties.maxAge());
		final String passwordChangeToken = reminderDays <= passwordExpiryProperties.linkFromDays()
				? oneTimeTokenService.issue(account, TokenPurpose.PASSWORD_EXPIRY, Duration.between(now, expiresAt), now)
				: null;
		account.recordExpiryReminder(reminderDays, now);
		applicationEventPublisher.publishEvent(
				new PasswordExpiryReminderEvent(account.getId(), account.getEmail(), expiresAt, passwordChangeToken));
	}
}
