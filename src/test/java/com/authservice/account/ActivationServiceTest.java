package com.authservice.account;

import com.authservice.common.error.BusinessException;
import com.authservice.common.error.ErrorCode;
import com.authservice.token.OneTimeToken;
import com.authservice.token.OneTimeTokenService;
import com.authservice.token.TokenPurpose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class ActivationServiceTest {
	private static final Instant NOW = Instant.parse("2026-11-20T10:00:00Z");
	private static final String RAW_TOKEN = "raw-token";

	@Mock
	private AccountRepository accountRepository;

	@Mock
	private OneTimeTokenService oneTimeTokenService;

	@Mock
	private ActivationTokenIssuer activationTokenIssuer;

	private ActivationService activationService;

	@BeforeEach
	void setUp() {
		activationService = new ActivationService(
				accountRepository,
				activationTokenIssuer,
				oneTimeTokenService,
				Clock.fixed(NOW, ZoneOffset.UTC)
		);
	}

	@Test
	void shouldActivateAccount_whenActivationTokenIsConsumed() {
		// given
		final Account account = Account.register("jan@example.com", "hash", NOW);
		final OneTimeToken token = OneTimeToken.issue(account, TokenPurpose.ACTIVATION, "hash", NOW, Duration.ofHours(24));
		when(oneTimeTokenService.consume(RAW_TOKEN, TokenPurpose.ACTIVATION, NOW)).thenReturn(token);

		// when
		activationService.activate(RAW_TOKEN);

		// then
		assertThat(account.getStatus()).isEqualTo(AccountStatus.ACTIVE);
	}

	@Test
	void shouldPropagateTokenError_whenTokenCannotBeConsumed() {
		// given
		when(oneTimeTokenService.consume(RAW_TOKEN, TokenPurpose.ACTIVATION, NOW))
				.thenThrow(new BusinessException(ErrorCode.TOKEN_EXPIRED));

		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> activationService.activate(RAW_TOKEN));

		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.TOKEN_EXPIRED);
	}

	@Test
	void shouldIssueNewActivationToken_whenResendIsRequestedForPendingAccount() {
		// given
		final Account account = Account.register("jan@example.com", "hash", NOW);
		when(accountRepository.findByEmail("jan@example.com")).thenReturn(Optional.of(account));

		// when
		activationService.resendActivationLink("  JAN@example.com ");

		// then
		verify(activationTokenIssuer).issue(account, NOW);
	}

	@Test
	void shouldDoNothing_whenResendIsRequestedForActiveAccount() {
		// given
		final Account account = Account.register("jan@example.com", "hash", NOW);
		account.activate(NOW);
		when(accountRepository.findByEmail("jan@example.com")).thenReturn(Optional.of(account));

		// when
		activationService.resendActivationLink("jan@example.com");

		// then
		verifyNoInteractions(activationTokenIssuer);
	}

	@Test
	void shouldDoNothing_whenResendIsRequestedForUnknownEmail() {
		// given
		when(accountRepository.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

		// when
		activationService.resendActivationLink("nobody@example.com");

		// then
		verifyNoInteractions(activationTokenIssuer);
	}
}
