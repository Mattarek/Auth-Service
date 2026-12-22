package com.authservice.auth;

import com.authservice.account.Account;
import com.authservice.account.AccountRepository;
import com.authservice.account.EmailNormalizer;
import com.authservice.account.PasswordExpiryProperties;
import com.authservice.common.error.BusinessException;
import com.authservice.common.error.ErrorCode;
import com.authservice.security.AccessToken;
import com.authservice.security.AccessTokenIssuer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

@Service
public class LoginService {
	private static final String TIMING_PROTECTION_PASSWORD = "timing-protection-password";
	private final AccountRepository accountRepository;
	private final PasswordEncoder passwordEncoder;
	private final AccessTokenIssuer accessTokenIssuer;
	private final LoginProperties loginProperties;
	private final Clock clock;
	private final String dummyPasswordHash;
	private final PasswordExpiryProperties passwordExpiryProperties;
	private final LoginMetrics loginMetrics;

	public LoginService(final AccountRepository accountRepository,
						final PasswordEncoder passwordEncoder,
						final AccessTokenIssuer accessTokenIssuer,
						final PasswordExpiryProperties passwordExpiryProperties,
						final LoginProperties loginProperties,
						final Clock clock,
						final LoginMetrics loginMetrics) {
		this.accountRepository = accountRepository;
		this.passwordEncoder = passwordEncoder;
		this.accessTokenIssuer = accessTokenIssuer;
		this.loginProperties = loginProperties;
		this.passwordExpiryProperties = passwordExpiryProperties;
		this.clock = clock;
		this.loginMetrics = loginMetrics;
		dummyPasswordHash = passwordEncoder.encode(TIMING_PROTECTION_PASSWORD);
	}

	@Transactional(noRollbackFor = BusinessException.class)
	public AccessToken login(final String rawEmail, final String rawPassword) {
		try {
			final AccessToken accessToken = authenticate(rawEmail, rawPassword);
			loginMetrics.recordSuccess();
			return accessToken;
		} catch (final BusinessException ex) {
			loginMetrics.recordFailure(ex.getErrorCode());
			throw ex;
		}
	}

	private AccessToken authenticate(final String rawEmail, final String rawPassword) {
		final Instant now = Instant.now(clock);
		final Optional<Account> found = accountRepository.findByEmail(EmailNormalizer.normalize(rawEmail));
		if (found.isEmpty()) {
			passwordEncoder.matches(rawPassword, dummyPasswordHash);
			throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
		}
		final Account account = found.get();
		if (account.isLockedAt(now)) {
			throw new BusinessException(ErrorCode.ACCOUNT_LOCKED);
		}
		if (!passwordEncoder.matches(rawPassword, account.getPasswordHash())) {
			account.registerFailedLogin(now, loginProperties.maxFailedAttempts(), loginProperties.lockDuration());
			throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
		}
		if (account.isPendingActivation()) {
			throw new BusinessException(ErrorCode.ACCOUNT_NOT_ACTIVATED);
		}
		if (account.isPasswordExpiredAt(now, passwordExpiryProperties.maxAge())) {
			throw new BusinessException(
					ErrorCode.PASSWORD_EXPIRED,
					"Password has expired, set a new one with the password reset flow"
			);
		}
		account.registerSuccessfulLogin(now);
		return accessTokenIssuer.issue(account.getId(), account.getRole(), now);
	}
}
