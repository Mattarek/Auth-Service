package com.authservice.account;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class AccountTest {
	private static final Instant NOW = Instant.parse("2026-11-24T10:00:00Z");
	private static final int MAX_FAILED_ATTEMPTS = 5;
	private static final Duration LOCK_DURATION = Duration.ofMinutes(15);
	private static final Duration MAX_PASSWORD_AGE = Duration.ofDays(180);

	private static Account newAccount() {
		return Account.register("jan@example.com", "hash", NOW);
	}

	private static void failLogin(final Account account, final int times) {
		for (int attempt = 0; attempt < times; attempt++) {
			account.registerFailedLogin(NOW, MAX_FAILED_ATTEMPTS, LOCK_DURATION);
		}
	}

	@Test
	void shouldNotBeExpired_whenPasswordIsYoungerThanMaxAge() {
		// given
		final Account account = newAccount();
		final Instant justBeforeExpiry = NOW.plus(MAX_PASSWORD_AGE).minusSeconds(1);

		// when
		final boolean expired = account.isPasswordExpiredAt(justBeforeExpiry, MAX_PASSWORD_AGE);

		// then
		assertThat(expired).isFalse();
	}

	@Test
	void shouldBeExpired_whenPasswordReachesMaxAge() {
		// given
		final Account account = newAccount();
		final Instant expiryMoment = NOW.plus(Duration.ofDays(180));

		// when
		final boolean expired = account.isPasswordExpiredAt(expiryMoment, MAX_PASSWORD_AGE);

		// then
		assertThat(expired).isTrue();
	}

	@Test
	void shouldStartNewExpiryPeriod_whenPasswordIsChanged() {
		// given
		final Account account = newAccount();
		final Instant changedAt = NOW.plus(Duration.ofDays(100));
		account.changePassword("new-hash", changedAt);

		// when
		final Instant expiredAt = account.passwordExpiresAt(MAX_PASSWORD_AGE);

		//then
		assertThat(expiredAt).isEqualTo(changedAt.plus(MAX_PASSWORD_AGE));
	}

	@Test
	void shouldReplaceHashAndRecordChangeTime_whenPasswordIsChanged() {
		// given
		final Account account = newAccount();
		final Instant later = NOW.plus(Duration.ofDays(1));

		// when
		account.changePassword("new-hash", later);

		// then
		assertThat(account.getPasswordHash()).isEqualTo("new-hash");
		assertThat(account.getPasswordChangedAt()).isEqualTo(later);
	}

	@Test
	void shouldNotBeLocked_whenAccountIsNew() {
		// given
		final Account account = newAccount();
		// when
		final boolean locked = account.isLockedAt(NOW);
		// then
		assertThat(locked).isFalse();
	}

	@Test
	void shouldNotLock_whenFailedAttemptsAreBelowLimit() {
		// given
		final Account account = newAccount();
		// when
		failLogin(account, MAX_FAILED_ATTEMPTS - 1);
		// then
		assertThat(account.isLockedAt(NOW)).isFalse();
		assertThat(account.getFailedLoginAttempts()).isEqualTo(MAX_FAILED_ATTEMPTS - 1);
	}

	@Test
	void shouldLockForConfiguredDuration_whenFailedAttemptsReachLimit() {
		// given
		final Account account = newAccount();
		// when
		failLogin(account, MAX_FAILED_ATTEMPTS);
		// then
		assertThat(account.isLockedAt(NOW)).isTrue();
		assertThat(account.getLockedUntil()).isEqualTo(NOW.plus(LOCK_DURATION));
		assertThat(account.getFailedLoginAttempts()).isZero();
	}

	@Test
	void shouldUnlock_whenLockDurationHasPassed() {
		// given
		final Account account = newAccount();
		failLogin(account, MAX_FAILED_ATTEMPTS);
		// when
		final boolean locked = account.isLockedAt(NOW.plus(LOCK_DURATION));
		// then
		assertThat(locked).isFalse();
	}

	@Test
	void shouldResetFailedAttempts_whenLoginSucceeds() {
		// given
		final Account account = newAccount();
		failLogin(account, MAX_FAILED_ATTEMPTS - 1);
		// when
		account.registerSuccessfulLogin(NOW);
		// then
		assertThat(account.getFailedLoginAttempts()).isZero();
		failLogin(account, MAX_FAILED_ATTEMPTS - 1);
		assertThat(account.isLockedAt(NOW)).isFalse();
	}
}
