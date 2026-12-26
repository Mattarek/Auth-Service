package com.authservice.passwordreset;

import com.authservice.account.Account;
import com.authservice.account.AccountRepository;
import com.authservice.account.EmailNormalizer;
import com.authservice.account.PasswordChangeService;
import com.authservice.account.PasswordChangeType;
import com.authservice.token.OneTimeToken;
import com.authservice.token.OneTimeTokenService;
import com.authservice.token.TokenProperties;
import com.authservice.token.TokenPurpose;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class PasswordResetService {
	private final AccountRepository accountRepository;
	private final OneTimeTokenService oneTimeTokenService;
	private final PasswordChangeService passwordChangeService;
	private final TokenProperties tokenProperties;
	private final ApplicationEventPublisher applicationEventPublisher;
	private final Clock clock;

	@Async
	@Transactional
	public void requestReset(final String rawEmail) {
		accountRepository.findByEmail(EmailNormalizer.normalize(rawEmail))
				.filter(Account::isActive)
				.ifPresent(this::issueResetToken);
	}

	@Transactional
	public void confirmReset(final String rawToken, final String newPassword) {
		final OneTimeToken oneTimeToken = oneTimeTokenService.consume(
				rawToken,
				TokenPurpose.PASSWORD_RESET,
				Instant.now(clock)
		);
		passwordChangeService.applyNewPassword(oneTimeToken.getAccount(), newPassword, PasswordChangeType.RESET);
	}

	private void issueResetToken(final Account account) {
		final String rawToken = oneTimeTokenService.issue(
				account,
				TokenPurpose.PASSWORD_RESET,
				tokenProperties.passwordResetValidity(),
				Instant.now(clock)
		);
		applicationEventPublisher.publishEvent(
				new PasswordResetTokenIssuedEvent(account.getId(), account.getEmail(), rawToken)
		);
	}
}
