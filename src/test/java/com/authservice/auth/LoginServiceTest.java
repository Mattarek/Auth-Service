package com.authservice.auth;

import com.authservice.account.Account;
import com.authservice.account.AccountRepository;
import com.authservice.account.PasswordExpiryProperties;
import com.authservice.account.Role;
import com.authservice.common.error.BusinessException;
import com.authservice.common.error.ErrorCode;
import com.authservice.security.AccessToken;
import com.authservice.security.AccessTokenIssuer;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginServiceTest {
	private static final Instant NOW = Instant.parse("2026-11-27T10:00:00Z");
	private static final String EMAIL = "jan@example.com";
	private static final String PASSWORD = "correcthorse1";
	private static final String WRONG_PASSWORD = "wrong-password1";
	private static final String PASSWORD_HASH = "stored-hash";
	private static final int MAX_FAILED_ATTEMPTS = 5;
	private static final Duration LOCK_DURATION = Duration.ofMinutes(15);
	private static final Duration MAX_PASSWORD_AGE = Duration.ofDays(180);
	@Mock
	private AccountRepository accountRepository;
	@Mock
	private PasswordEncoder passwordEncoder;
	@Mock
	private AccessTokenIssuer accessTokenIssuer;
	private MeterRegistry meterRegistry;
	private LoginService loginService;

	@BeforeEach
	void setUp() {
		meterRegistry = new SimpleMeterRegistry();
		loginService = new LoginService(
				accountRepository,
				passwordEncoder,
				accessTokenIssuer,
				new PasswordExpiryProperties(MAX_PASSWORD_AGE, List.of(30, 14, 7, 3, 1), 7),
				new LoginProperties(MAX_FAILED_ATTEMPTS, LOCK_DURATION),
				Clock.fixed(NOW, ZoneOffset.UTC),
				new LoginMetrics(meterRegistry)
		);
	}

	@Test
	void shouldCountSuccessfulLogin_whenAccessTokenIsIssued() {
		// given
		final Account account = givenStoredAccount(true);
		when(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).thenReturn(true);
		when(accessTokenIssuer.issue(account.getId(), Role.USER, NOW))
				.thenReturn(new AccessToken("jwt", NOW, NOW.plus(Duration.ofMinutes(15))));

		// when
		loginService.login(EMAIL, PASSWORD);

		// then
		assertThat(loginAttempts(LoginMetrics.SUCCESS)).isEqualTo(1.0);
	}

	@Test
	void shouldCountFailureByErrorCode_whenLoginIsRejected() {
		// given
		when(accountRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

		// when
		catchThrowableOfType(BusinessException.class, () -> loginService.login(EMAIL, PASSWORD));

		// then
		assertThat(loginAttempts("invalid_credentials")).isEqualTo(1.0);
		assertThat(meterRegistry.find(LoginMetrics.LOGIN_ATTEMPTS).tag(LoginMetrics.OUTCOME_TAG, LoginMetrics.SUCCESS).counter())
				.isNull();
	}

	@Test
	void shouldRejectWithPasswordExpired_whenPasswordIsOlderThanMaxAge() {
		// given
		final Account account = Account.register(EMAIL, PASSWORD_HASH, NOW.minus(MAX_PASSWORD_AGE));
		account.activate(NOW.minus(MAX_PASSWORD_AGE));
		when(accountRepository.findByEmail(EMAIL)).thenReturn(Optional.of(account));
		when(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).thenReturn(true);

		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> loginService.login(EMAIL, PASSWORD)
		);

		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.PASSWORD_EXPIRED);
		verifyNoInteractions(accessTokenIssuer);
	}

	@Test
	void shouldIssueAccessToken_whenCredentialsAreValidAndAccountIsActive() {
		// given
		final Account account = givenStoredAccount(true);
		when(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).thenReturn(true);
		final AccessToken expectedToken = new AccessToken("jwt", NOW, NOW.plus(Duration.ofMinutes(15)));
		when(accessTokenIssuer.issue(account.getId(), Role.USER, NOW)).thenReturn(expectedToken);

		// when
		final AccessToken token = loginService.login("  JAN@example.com ", PASSWORD);

		// then
		assertThat(token).isEqualTo(expectedToken);
	}

	@Test
	void shouldRejectWithInvalidCredentials_whenEmailIsUnknown() {
		// given
		when(accountRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> loginService.login(EMAIL, PASSWORD));

		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
		verify(passwordEncoder).matches(eq(PASSWORD), any());
		verifyNoInteractions(accessTokenIssuer);
	}

	@Test
	void shouldRejectWithInvalidCredentialsAndCountFailure_whenPasswordIsWrong() {
		// given
		final Account account = givenStoredAccount(true);
		when(passwordEncoder.matches(WRONG_PASSWORD, PASSWORD_HASH)).thenReturn(false);

		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> loginService.login(EMAIL, WRONG_PASSWORD));

		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
		assertThat(account.getFailedLoginAttempts()).isEqualTo(1);
	}

	@Test
	void shouldLockAccount_whenMaxFailedAttemptsIsReached() {
		// given
		final Account account = givenStoredAccount(true);
		when(passwordEncoder.matches(WRONG_PASSWORD, PASSWORD_HASH)).thenReturn(false);

		// when
		for (int attempt = 0; attempt < MAX_FAILED_ATTEMPTS; attempt++) {
			catchThrowableOfType(BusinessException.class, () -> loginService.login(EMAIL, WRONG_PASSWORD));
		}

		// then
		assertThat(account.isLockedAt(NOW)).isTrue();
	}

	@Test
	void shouldRejectWithAccountLockedWithoutCheckingPassword_whenAccountIsLocked() {
		// given
		final Account account = givenStoredAccount(true);
		for (int attempt = 0; attempt < MAX_FAILED_ATTEMPTS; attempt++) {
			account.registerFailedLogin(NOW, MAX_FAILED_ATTEMPTS, LOCK_DURATION);
		}

		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> loginService.login(EMAIL, PASSWORD));

		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.ACCOUNT_LOCKED);
		verify(passwordEncoder, never()).matches(anyString(), eq(PASSWORD_HASH));
	}

	@Test
	void shouldRejectWithAccountNotActivated_whenPasswordIsCorrectButAccountIsPending() {
		// given
		givenStoredAccount(false);
		when(passwordEncoder.matches(PASSWORD, PASSWORD_HASH)).thenReturn(true);

		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> loginService.login(EMAIL, PASSWORD));

		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.ACCOUNT_NOT_ACTIVATED);
		verifyNoInteractions(accessTokenIssuer);
	}

	@Test
	void shouldRejectWithInvalidCredentials_whenAccountIsPendingAndPasswordIsWrong() {
		// given
		givenStoredAccount(false);
		when(passwordEncoder.matches(WRONG_PASSWORD, PASSWORD_HASH)).thenReturn(false);

		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> loginService.login(EMAIL, WRONG_PASSWORD));

		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_CREDENTIALS);
	}

	private Account givenStoredAccount(final boolean active) {
		final Account account = Account.register(EMAIL, PASSWORD_HASH, NOW);
		if (active) {
			account.activate(NOW);
		}
		when(accountRepository.findByEmail(EMAIL)).thenReturn(Optional.of(account));
		return account;
	}

	private double loginAttempts(final String outcome) {
		return meterRegistry.get(LoginMetrics.LOGIN_ATTEMPTS).tag(LoginMetrics.OUTCOME_TAG, outcome).counter().count();
	}
}
