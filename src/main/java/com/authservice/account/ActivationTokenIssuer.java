package com.authservice.account;

import com.authservice.token.OneTimeTokenService;
import com.authservice.token.TokenProperties;
import com.authservice.token.TokenPurpose;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
@RequiredArgsConstructor
class ActivationTokenIssuer {
	private final TokenProperties tokenProperties;
	private final ApplicationEventPublisher applicationEventPublisher;
	private final OneTimeTokenService oneTimeTokenService;

	void issue(final Account account, final Instant now) {
		final String rawToken = oneTimeTokenService.issue(
				account,
				TokenPurpose.ACTIVATION,
				tokenProperties.activationValidity(),
				now
		);

		applicationEventPublisher.publishEvent(
				new ActivationTokenIssuedEvent(account.getId(), account.getEmail(), rawToken)
		);
	}
}
