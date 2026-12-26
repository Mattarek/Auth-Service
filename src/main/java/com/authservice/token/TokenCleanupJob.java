package com.authservice.token;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class TokenCleanupJob {
	private final OneTimeTokenService oneTimeTokenService;
	private final TokenCleanupProperties tokenCleanupProperties;
	private final Clock clock;

	@Scheduled(cron = "${auth.tokens.cleanup.cron}")
	void purgeExpiredTokens() {
		final Instant cutoff = Instant.now(clock).minus(tokenCleanupProperties.retention());
		final int deleted = oneTimeTokenService.purgeExpiredBefore(cutoff);
		log.info("Purged {} one-time tokens expired before {}", deleted, cutoff);
	}
}
