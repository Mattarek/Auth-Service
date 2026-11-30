package com.authservice.security;

import com.authservice.account.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class PasswordChangeTokenValidator implements OAuth2TokenValidator<Jwt> {
	private static final OAuth2Error TOKEN_REVOKED = new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "The token was issued before the last password change", null);
	private final AccountRepository accountRepository;

	private static boolean isIssuedBefore(final Instant issuedAt, final Instant passwordChangedAt) {
		return issuedAt.isBefore(passwordChangedAt.truncatedTo(ChronoUnit.SECONDS));
	}

	@Override
	public OAuth2TokenValidatorResult validate(final Jwt jwt) {
		final Optional<Instant> passwordChangedAt =
				accountRepository.findPasswordChangedAtById(UUID.fromString(jwt.getSubject()));
		if (passwordChangedAt.isEmpty() || isIssuedBefore(jwt.getIssuedAt(), passwordChangedAt.get())) {
			return OAuth2TokenValidatorResult.failure(TOKEN_REVOKED);
		}
		return OAuth2TokenValidatorResult.success();
	}
}
