package com.authservice.account;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UuidGenerator;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Account {
	@Id
	@GeneratedValue
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	private String email;

	private String passwordHash;

	@Enumerated(EnumType.STRING)
	private AccountStatus status;

	@Enumerated(EnumType.STRING)
	private Role role;

	private Instant passwordChangedAt;

	private int failedLoginAttempts;

	private Instant lockedUntil;
	private Integer lastExpiryReminderDays;

	@Version
	private Long version;
	private Instant createdAt;
	private Instant updatedAt;

	public static Account register(final String email, final String passwordHash, final Instant now) {
		Objects.requireNonNull(email, "email must not be null");
		Objects.requireNonNull(passwordHash, "passwordHash must not be null");
		Objects.requireNonNull(now, "now must not be null");

		final Account account = new Account();
		account.email = email;
		account.passwordHash = passwordHash;
		account.status = AccountStatus.PENDING_ACTIVATION;
		account.role = Role.USER;
		account.passwordChangedAt = now;
		account.createdAt = now;
		account.updatedAt = now;

		return account;
	}

	public boolean isLockedAt(final Instant now) {
		return lockedUntil != null && now.isBefore(lockedUntil);
	}

	public void registerFailedLogin(final Instant now, final int maxFailedAttempts, final Duration lockDuration) {
		Objects.requireNonNull(now, "now must not be null");
		Objects.requireNonNull(lockDuration, "lockDuration must not be null");
		failedLoginAttempts++;

		if (failedLoginAttempts >= maxFailedAttempts) {
			lockedUntil = now.plus(lockDuration);
			failedLoginAttempts = 0;
		}

		updatedAt = now;
	}

	public void registerSuccessfulLogin(final Instant now) {
		Objects.requireNonNull(now, "now must not be null");
		if (failedLoginAttempts == 0 && lockedUntil == null) {
			return;
		}

		failedLoginAttempts = 0;
		lockedUntil = null;
		updatedAt = now;
	}

	public void changePassword(final String newPasswordHash, final Instant now) {
		Objects.requireNonNull(newPasswordHash, "newPasswordHash must not be null");
		Objects.requireNonNull(now, "now must not be null");
		passwordHash = newPasswordHash;
		passwordChangedAt = now;
		lastExpiryReminderDays = null;
		updatedAt = now;
	}

	public void activate(final Instant now) {
		Objects.requireNonNull(now, "now must not be null");
		if (!isPendingActivation()) {
			throw new IllegalStateException("Only an account pending activation can be activated");
		}
		status = AccountStatus.ACTIVE;
		updatedAt = now;
	}

	public Instant passwordExpiresAt(final Duration maxPasswordAge) {
		Objects.requireNonNull(maxPasswordAge, "maxPasswordAge must not be null");
		return passwordChangedAt.plus(maxPasswordAge);
	}

	public boolean isPasswordExpiredAt(final Instant now, final Duration maxPasswordAge) {
		Objects.requireNonNull(now, "now must not be null");
		return !now.isBefore(passwordExpiresAt(maxPasswordAge));
	}

	public OptionalInt dueExpiryReminder(
			final Instant now,
			final Duration maxPasswordAge,
			final List<Integer> reminderdays
	) {
		Objects.requireNonNull(reminderdays, "reminderDays must not be null");
		if (isPasswordExpiredAt(now, maxPasswordAge)) {
			return OptionalInt.empty();
		}
		final Duration timeLeft = Duration.between(now, passwordExpiresAt(maxPasswordAge));

		return reminderdays.stream()
				.mapToInt(Integer::intValue)
				.filter(days -> timeLeft.compareTo(Duration.ofDays(days)) <= 0)
				.filter(days -> lastExpiryReminderDays == null || days < lastExpiryReminderDays)
				.min();
	}

	public void recordExpiryReminder(final int reminderDays, final Instant now) {
		Objects.requireNonNull(now, "now must not be null");
		lastExpiryReminderDays = reminderDays;
		updatedAt = now;
	}

	public boolean isPendingActivation() {
		return status == AccountStatus.PENDING_ACTIVATION;
	}

	public boolean isActive() {
		return status == AccountStatus.ACTIVE;
	}
}
