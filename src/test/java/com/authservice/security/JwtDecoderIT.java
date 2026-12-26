package com.authservice.security;

import com.authservice.TestcontainersConfiguration;
import com.authservice.account.Account;
import com.authservice.account.RegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class JwtDecoderIT {
	private static final String PASSWORD = "correcthorse1";

	@Autowired
	private RegistrationService registrationService;

	@Autowired
	private AccessTokenIssuer accessTokenIssuer;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Test
	void shouldAcceptTokenWhenIssuedAfterLastPasswordChange() {
		// given
		final Account account = registrationService.register("decoder-valid-it@example.com", PASSWORD);
		final AccessToken token = accessTokenIssuer.issue(account.getId(), account.getRole(), account.getPasswordChangedAt());
		// when
		final Jwt jwt = jwtDecoder.decode(token.value());
		// then
		assertThat(jwt.getSubject()).isEqualTo(account.getId().toString());
	}

	@Test
	void shouldRejectTokenWhenIssuedBeforeLastPasswordChange() {
		// given
		final Account account = registrationService.register("decoder-revoked-it@example.com", PASSWORD);
		final AccessToken token = accessTokenIssuer.issue(
				account.getId(), account.getRole(), account.getPasswordChangedAt().minusSeconds(5));
		// when / then
		assertThatThrownBy(() -> jwtDecoder.decode(token.value()))
				.isInstanceOf(JwtValidationException.class)
				.hasMessageContaining("issued before the last password change");
	}
}