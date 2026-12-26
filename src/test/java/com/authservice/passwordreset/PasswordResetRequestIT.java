package com.authservice.passwordreset;

import com.authservice.TestcontainersConfiguration;
import com.authservice.account.Account;
import com.authservice.account.AccountRepository;
import com.authservice.notification.MockNotificationClient;
import com.authservice.notification.PasswordResetLinkNotification;
import com.authservice.token.OneTimeTokenRepository;
import com.authservice.token.TokenGenerator;
import com.authservice.token.TokenPurpose;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class PasswordResetRequestIT {
	private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(5);
	private static final Duration QUIET_PERIOD = Duration.ofMillis(500);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private AccountRepository accountRepository;

	@Autowired
	private OneTimeTokenRepository oneTimeTokenRepository;

	@Autowired
	private TokenGenerator tokenGenerator;

	@Autowired
	private MockNotificationClient mockNotificationClient;

	@Test
	void shouldSendResetLinkWithStoredToken_whenAccountIsActive() throws Exception {
		// given
		final String email = givenActiveAccount();

		// when
		final ResultActions result = requestReset(email);

		// then
		result.andExpect(status().isAccepted())
				.andExpect(content().string(""));
		await().atMost(ASYNC_TIMEOUT).until(() -> !resetLinksSentTo(email).isEmpty());
		final String token = resetLinksSentTo(email).getFirst().token();
		assertThat(oneTimeTokenRepository.findByTokenHashAndPurpose(tokenGenerator.hash(token), TokenPurpose.PASSWORD_RESET))
				.isPresent();
	}

	@Test
	void shouldReturnSameResponseWithoutSendingAnything_whenEmailIsUnknown() throws Exception {
		// given
		final String email = uniqueEmail();

		// when
		final ResultActions result = requestReset(email);

		// then
		result.andExpect(status().isAccepted())
				.andExpect(content().string(""));
		await().during(QUIET_PERIOD).atMost(ASYNC_TIMEOUT).until(() -> resetLinksSentTo(email).isEmpty());
	}

	@Test
	void shouldReturnSameResponseWithoutSendingAnything_whenAccountIsNotActivated() throws Exception {
		// given
		final String email = givenPendingAccount();

		// when
		final ResultActions result = requestReset(email);

		// then
		result.andExpect(status().isAccepted())
				.andExpect(content().string(""));
		await().during(QUIET_PERIOD).atMost(ASYNC_TIMEOUT).until(() -> resetLinksSentTo(email).isEmpty());
	}

	private String givenActiveAccount() {
		final Account account = Account.register(uniqueEmail(), "irrelevant-hash", Instant.now());
		account.activate(Instant.now());
		return accountRepository.save(account).getEmail();
	}

	private String givenPendingAccount() {
		return accountRepository.save(Account.register(uniqueEmail(), "irrelevant-hash", Instant.now())).getEmail();
	}

	private static String uniqueEmail() {
		return "reset-" + UUID.randomUUID() + "@example.com";
	}

	private ResultActions requestReset(final String email) throws Exception {
		return mockMvc.perform(post("/api/v1/password-reset/requests")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email": "%s"}
						""".formatted(email)));
	}

	private List<PasswordResetLinkNotification> resetLinksSentTo(final String email) {
		return mockNotificationClient.sentNotifications().stream()
				.filter(PasswordResetLinkNotification.class::isInstance)
				.map(PasswordResetLinkNotification.class::cast)
				.filter(notification -> notification.email().equals(email))
				.toList();
	}
}
