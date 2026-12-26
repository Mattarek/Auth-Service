package com.authservice.passwordreset;

import com.authservice.account.Account;
import com.authservice.account.AccountRepository;
import com.authservice.account.PasswordChangeService;
import com.authservice.account.PasswordChangeType;
import com.authservice.common.error.BusinessException;
import com.authservice.common.error.ErrorCode;
import com.authservice.token.OneTimeToken;
import com.authservice.token.OneTimeTokenService;
import com.authservice.token.TokenProperties;
import com.authservice.token.TokenPurpose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {
	private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
	private static final Duration RESET_VALIDITY = Duration.ofMinutes(30);
	private static final String EMAIL = "jan@example.com";
	private static final String RAW_TOKEN = "raw-token";
	private static final String NEW_PASSWORD = "newpassword2";

	@Mock
	private AccountRepository accountRepository;

	@Mock
	private OneTimeTokenService oneTimeTokenService;

	@Mock
	private PasswordChangeService passwordChangeService;

	@Mock
	private ApplicationEventPublisher applicationEventPublisher;

	private PasswordResetService passwordResetService;

	@BeforeEach
	void setUp() {
		passwordResetService = new PasswordResetService(
				accountRepository,
				oneTimeTokenService,
				passwordChangeService,
				new TokenProperties(Duration.ofHours(24), RESET_VALIDITY),
				applicationEventPublisher,
				Clock.fixed(NOW, ZoneOffset.UTC)
		);
	}

	@Test
	void shouldIssueResetTokenAndPublishEvent_whenAccountIsActive() {
		// given
		final Account account = createActiveAccount();
		when(accountRepository.findByEmail(EMAIL)).thenReturn(Optional.of(account));
		when(oneTimeTokenService.issue(account, TokenPurpose.PASSWORD_RESET, RESET_VALIDITY, NOW))
				.thenReturn(RAW_TOKEN);

		final ArgumentCaptor<PasswordResetTokenIssuedEvent> eventArgumentCaptor =
				ArgumentCaptor.forClass(PasswordResetTokenIssuedEvent.class);

		// when
		passwordResetService.requestReset("  JAN@example.com ");

		// then
		verify(applicationEventPublisher).publishEvent(eventArgumentCaptor.capture());
		assertThat(eventArgumentCaptor.getValue().email()).isEqualTo(EMAIL);
		assertThat(eventArgumentCaptor.getValue().resetToken()).isEqualTo(RAW_TOKEN);
	}

	@Test
	void shouldDoNothing_whenAccountIsPendingActivation() {
		// given
		final Account account = Account.register(EMAIL, "hash", NOW);
		when(accountRepository.findByEmail(EMAIL)).thenReturn(Optional.of(account));

		// when
		passwordResetService.requestReset(EMAIL);

		// then
		verifyNoInteractions(oneTimeTokenService, applicationEventPublisher);
	}

	@Test
	void shouldDoNothing_whenEmailIsUnknown() {
		// given
		when(accountRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

		// when
		passwordResetService.requestReset(EMAIL);

		// then
		verifyNoInteractions(oneTimeTokenService, applicationEventPublisher);
	}

	@Test
	void shouldApplyNewPasswordToTokenOwner_whenResetTokenIsValid() {
		// given
		final Account account = createActiveAccount();
		final OneTimeToken oneTimeToken = OneTimeToken.issue(
				account, TokenPurpose.PASSWORD_RESET, "token-hash", NOW, RESET_VALIDITY
		);

		when(oneTimeTokenService.consume(RAW_TOKEN, TokenPurpose.PASSWORD_RESET, NOW)).thenReturn(oneTimeToken);

		// when
		passwordResetService.confirmReset(RAW_TOKEN, NEW_PASSWORD);

		// then
		verify(passwordChangeService).applyNewPassword(account, NEW_PASSWORD, PasswordChangeType.RESET);
	}

	@Test
	void shouldNotTouchPassword_whenResetTokenIsInvalid() {
		// given
		when(oneTimeTokenService.consume("unknown-token", TokenPurpose.PASSWORD_RESET, NOW))
				.thenThrow(new BusinessException(ErrorCode.TOKEN_INVALID));

		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> passwordResetService.confirmReset("unknown-token", NEW_PASSWORD));

		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.TOKEN_INVALID);
		verifyNoInteractions(passwordChangeService);
	}

	private Account createActiveAccount() {
		final Account account = Account.register(EMAIL, "hash", NOW);
		account.activate(NOW);
		return account;
	}
}
