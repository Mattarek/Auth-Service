package com.authservice.token;

import com.authservice.TestcontainersConfiguration;
import com.authservice.account.Account;
import com.authservice.account.AccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
public class TokenCleanupJobIT {
	private static final Duration VALIDITY = Duration.ofDays(1);

	@Autowired
	private TokenCleanupJob tokenCleanupJob;

	@Autowired
	private AccountRepository accountRepository;

	@Autowired
	private OneTimeTokenRepository oneTimeTokenRepository;

	@Autowired
	private Clock clock;

	private static String uniqueHash() {
		final String hex = UUID.randomUUID().toString().replace("-", "");
		return hex + hex;
	}

	private OneTimeToken saveToken(final Account account, final Instant issueAt) {
		return oneTimeTokenRepository.saveAndFlush(
				OneTimeToken.issue(account, TokenPurpose.PASSWORD_RESET, uniqueHash(), issueAt, VALIDITY)
		);
	}

	@Test
	void shouldDeleteOnlyTokensExpiredLongerThanRetentionWhenCleanupRuns() {
		// given
		final Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
		final Account account = accountRepository.saveAndFlush(
				Account.register("cleanup-" + UUID.randomUUID() + "@example.com", "hash", now)
		);

		final OneTimeToken expiredLongAgo = saveToken(account, now.minus(Duration.ofDays(10)));
		final OneTimeToken expiredRecently = saveToken(account, now.minus(Duration.ofDays(3)));
		final OneTimeToken stillValid = saveToken(account, now);

		// when
		tokenCleanupJob.purgeExpiredTokens();

		// then
		assertThat(oneTimeTokenRepository.findById(expiredLongAgo.getId())).isEmpty();
		assertThat(oneTimeTokenRepository.findById(expiredRecently.getId())).isPresent();
		assertThat(oneTimeTokenRepository.findById(stillValid.getId())).isPresent();
	}
}
