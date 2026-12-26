package com.authservice.security;

import com.authservice.account.AccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class PasswordChangeTokenValidatorTest {
	private static final UUID ACCOUNT_ID = UUID.fromString("0193a3c2-7b1e-7cc0-9b0a-1f2e3d4c5b6a");
	private static final Instant PASSWORD_CHANGED_AT = Instant.parse("2026-11-30T10:00:00.700Z");

	@Mock
	private AccountRepository accountRepository;
	private PasswordChangeTokenValidator validator;

	private static Jwt tokenIssuedAt(final Instant issuedAt) {
		return Jwt.withTokenValue("token")
				.header("alg", "RS256")
				.subject(ACCOUNT_ID.toString())
				.issuedAt(issuedAt)
				.expiresAt(issuedAt.plusSeconds(900))
				.build();
	}

	@BeforeEach
	void setUp() {
		validator = new PasswordChangeTokenValidator(accountRepository);
	}

	@Test
	void shouldAcceptTokenWhenIssuedAfterPasswordChange() {
		// given
		givenPasswordChangedAt(PASSWORD_CHANGED_AT);
		// when
		final OAuth2TokenValidatorResult result = validator.validate(tokenIssuedAt(Instant.parse("2026-11-30T10:05:00Z")));
		// then
		assertThat(result.hasErrors()).isFalse();
	}

	@Test
	void shouldRejectTokenWhenIssuedBeforePasswordChange() {
		// given
		givenPasswordChangedAt(PASSWORD_CHANGED_AT);
		// when
		final OAuth2TokenValidatorResult result = validator.validate(tokenIssuedAt(Instant.parse("2026-11-30T09:59:59Z")));
		// then
		assertThat(result.hasErrors()).isTrue();
	}

	@Test
	void shouldAcceptTokenWhenIssuedInSameSecondAsPasswordChange() {
		// given
		givenPasswordChangedAt(PASSWORD_CHANGED_AT);
		// when
		final OAuth2TokenValidatorResult result = validator.validate(tokenIssuedAt(Instant.parse("2026-11-30T10:00:00Z")));
		// then
		assertThat(result.hasErrors()).isFalse();
	}

	@Test
	void shouldRejectTokenWhenAccountNoLongerExists() {
		// given
		when(accountRepository.findPasswordChangedAtById(ACCOUNT_ID)).thenReturn(Optional.empty());
		// when
		final OAuth2TokenValidatorResult result = validator.validate(tokenIssuedAt(Instant.parse("2026-11-30T10:05:00Z")));
		// then
		assertThat(result.hasErrors()).isTrue();
	}

	private void givenPasswordChangedAt(final Instant passwordChangedAt) {
		when(accountRepository.findPasswordChangedAtById(ACCOUNT_ID))
				.thenReturn(Optional.of(passwordChangedAt));
	}
}
