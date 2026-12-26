package com.authservice.account;

import com.authservice.token.OneTimeToken;
import com.authservice.token.OneTimeTokenService;
import com.authservice.token.TokenPurpose;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class ActivationService {
	private final AccountRepository accountRepository;
	private final ActivationTokenIssuer activationTokenIssuer;
	private final OneTimeTokenService oneTimeTokenService;
	private final Clock clock;

	@Transactional
	public void resendActivationLink(final String rawEmail) {
		accountRepository.findByEmail(EmailNormalizer.normalize(rawEmail))
				.filter(Account::isPendingActivation)
				.ifPresent(account -> activationTokenIssuer.issue(account, Instant.now(clock)));
	}

	@Transactional
	public void activate(final String rawToken) {
		final Instant now = Instant.now(clock);
		final OneTimeToken token = oneTimeTokenService.consume(rawToken, TokenPurpose.ACTIVATION, now);
		token.getAccount().activate(now);
	}
}
