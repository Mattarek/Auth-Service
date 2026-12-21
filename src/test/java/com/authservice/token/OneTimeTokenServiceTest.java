package com.authservice.token;

import com.authservice.account.Account;
import com.authservice.common.error.BusinessException;
import com.authservice.common.error.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class OneTimeTokenServiceTest {
	private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
	private static final Duration VALIDITY = Duration.ofMinutes(30);
	private static final String RAW_TOKEN = "raw-token";
	private static final String TOKEN_HASH = "token-hash";
	private final Account account = Account.register("jan@example.pl", "hash", NOW);

	@Mock
	private OneTimeTokenRepository oneTimeTokenRepository;

	@Mock
	private TokenGenerator tokenGenerator;
	private OneTimeTokenService oneTimeTokenService;

	@BeforeEach
	void setUp() {
		oneTimeTokenService = new OneTimeTokenService(oneTimeTokenRepository, tokenGenerator);
	}

	@Test
	void shouldReplaceUnusedTokensAndStoreOnlyHash_whenIssuing() {
		// given
		when(tokenGenerator.generate()).thenReturn(new GeneratedToken(RAW_TOKEN, TOKEN_HASH));
		final ArgumentCaptor<OneTimeToken> tokenCaptor = ArgumentCaptor.forClass(OneTimeToken.class);
		// when
		final String rawToken = oneTimeTokenService.issue(account, TokenPurpose.PASSWORD_RESET, VALIDITY, NOW);
		// then
		assertThat(rawToken).isEqualTo(RAW_TOKEN);
		final InOrder order = inOrder(oneTimeTokenRepository);
		order.verify(oneTimeTokenRepository).deleteUnused(account, TokenPurpose.PASSWORD_RESET);
		order.verify(oneTimeTokenRepository).save(tokenCaptor.capture());
		assertThat(tokenCaptor.getValue().getTokenHash()).isEqualTo(TOKEN_HASH);
		assertThat(tokenCaptor.getValue().getExpiresAt()).isEqualTo(NOW.plus(VALIDITY));
	}

	@Test
	void shouldMarkTokenUsed_whenConsumingValidToken() {
		// given
		final OneTimeToken token = givenStoredToken(NOW.minus(Duration.ofMinutes(1)));
		// when
		final OneTimeToken consumed = oneTimeTokenService.consume(RAW_TOKEN, TokenPurpose.PASSWORD_RESET, NOW);
		// then
		assertThat(consumed).isSameAs(token);
		assertThat(token.getUsedAt()).isEqualTo(NOW);
	}

	@Test
	void shouldRejectAsInvalid_whenTokenIsUnknown() {
		// given
		when(tokenGenerator.hash(RAW_TOKEN)).thenReturn(TOKEN_HASH);
		when(oneTimeTokenRepository.findByTokenHashAndPurpose(TOKEN_HASH, TokenPurpose.PASSWORD_RESET))
				.thenReturn(Optional.empty());
		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> oneTimeTokenService.consume(RAW_TOKEN, TokenPurpose.PASSWORD_RESET, NOW));
		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.TOKEN_INVALID);
	}

	@Test
	void shouldRejectAsInvalid_whenTokenWasAlreadyUsed() {
		// given
		final OneTimeToken token = givenStoredToken(NOW.minus(Duration.ofMinutes(1)));
		token.markUsed(NOW.minus(Duration.ofSeconds(30)));
		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> oneTimeTokenService.consume(RAW_TOKEN, TokenPurpose.PASSWORD_RESET, NOW));
		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.TOKEN_INVALID);
	}

	@Test
	void shouldRejectAsExpiredWithoutMarkingUsed_whenValidityHasPassed() {
		// given
		final OneTimeToken token = givenStoredToken(NOW.minus(VALIDITY));
		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> oneTimeTokenService.consume(RAW_TOKEN, TokenPurpose.PASSWORD_RESET, NOW));
		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.TOKEN_EXPIRED);
		assertThat(token.isUsed()).isFalse();
	}

	private OneTimeToken givenStoredToken(final Instant issuedAt) {
		final OneTimeToken token = OneTimeToken.issue(account, TokenPurpose.PASSWORD_RESET, TOKEN_HASH, issuedAt, VALIDITY);
		when(tokenGenerator.hash(RAW_TOKEN)).thenReturn(TOKEN_HASH);
		when(oneTimeTokenRepository.findByTokenHashAndPurpose(TOKEN_HASH, TokenPurpose.PASSWORD_RESET))
				.thenReturn(Optional.of(token));
		return token;
	}

	@Test
	void shouldKeepEarlierTokens_whenIssuingTokenOfPurposeWithManyActiveTokens() {
		// given
		when(tokenGenerator.generate()).thenReturn(new GeneratedToken(RAW_TOKEN, TOKEN_HASH));

		// when
		final String rawToken = oneTimeTokenService.issue(account, TokenPurpose.PASSWORD_EXPIRY, VALIDITY, NOW);

		// then
		assertThat(rawToken).isEqualTo(RAW_TOKEN);
		verify(oneTimeTokenRepository, never()).deleteUnused(any(), any());
		verify(oneTimeTokenRepository).save(any(OneTimeToken.class));
	}
}
