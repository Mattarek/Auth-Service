package com.authservice.account;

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

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActivationTokenIssuerTest {
	private static final Instant NOW = Instant.parse("2026-11-21T10:00:00Z");
	private static final Duration ACTIVATION_VALIDITY = Duration.ofHours(24);
	private final Account account = Account.register("jan@example.com", "hash", NOW);
	@Mock
	private OneTimeTokenService oneTimeTokenService;
	@Mock
	private ApplicationEventPublisher eventPublisher;
	private ActivationTokenIssuer activationTokenIssuer;

	@BeforeEach
	void setUp() {
		activationTokenIssuer = new ActivationTokenIssuer(
				new TokenProperties(ACTIVATION_VALIDITY, Duration.ofMinutes(30)),
				eventPublisher,
				oneTimeTokenService
		);
	}

	@Test
	void shouldIssueActivationTokenAndPublishEventWithRawValue() {
		// given
		when(oneTimeTokenService.issue(account, TokenPurpose.ACTIVATION, ACTIVATION_VALIDITY, NOW)).thenReturn("raw-token");
		final ArgumentCaptor<ActivationTokenIssuedEvent> eventCaptor =
				ArgumentCaptor.forClass(ActivationTokenIssuedEvent.class);

		// when
		activationTokenIssuer.issue(account, NOW);

		// then
		verify(eventPublisher).publishEvent(eventCaptor.capture());
		assertThat(eventCaptor.getValue().email()).isEqualTo("jan@example.com");
		assertThat(eventCaptor.getValue().activationToken()).isEqualTo("raw-token");
	}
}
