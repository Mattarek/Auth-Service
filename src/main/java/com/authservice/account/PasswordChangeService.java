package com.authservice.account;

import com.authservice.common.error.BusinessException;
import com.authservice.common.error.ErrorCode;
import com.authservice.common.error.FieldValidationException;
import com.authservice.common.error.FieldViolation;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PasswordChangeService {
	private static final String NEW_PASSWORD_FIELD = "newPassword";
	private final AccountRepository accountRepository;
	private final PasswordPolicy passwordPolicy;
	private final PasswordEncoder passwordEncoder;
	private final ApplicationEventPublisher eventPublisher;
	private final Clock clock;
	private final AccountMetrics accountMetrics;

	@Transactional
	public void changePassword(final UUID accountId, final String currentPassword, final String newPassword) {
		final Account account = accountRepository.findById(accountId)
				.orElseThrow(() -> new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED));

		if (!passwordEncoder.matches(currentPassword, account.getPasswordHash())) {
			throw new BusinessException(ErrorCode.CURRENT_PASSWORD_INCORRECT);
		}

		applyNewPassword(account, newPassword, PasswordChangeType.CHANGE);
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public void applyNewPassword(final Account account, final String newPassword, final PasswordChangeType type) {
		validateNewPassword(account, newPassword);
		account.changePassword(passwordEncoder.encode(newPassword), Instant.now(clock));
		eventPublisher.publishEvent(new PasswordChangedEvent(account.getId(), account.getEmail()));
		accountMetrics.recordPasswordChange(type);
	}

	private void validateNewPassword(final Account account, final String newPassword) {
		final List<FieldViolation> violations = new ArrayList<>();

		passwordPolicy.validate(newPassword, account.getEmail())
				.forEach(message -> violations.add(new FieldViolation(NEW_PASSWORD_FIELD, message)));

		if (passwordEncoder.matches(newPassword, account.getPasswordHash())) {
			violations.add(new FieldViolation(NEW_PASSWORD_FIELD, "must be different from the current password"));
		}

		if (!violations.isEmpty()) {
			throw new FieldValidationException(violations);
		}
	}
}
