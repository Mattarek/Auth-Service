package com.authservice.auth;

import com.authservice.TestcontainersConfiguration;
import com.authservice.account.ActivationService;
import com.authservice.account.RegistrationService;
import com.authservice.notification.ActivationLinkNotification;
import com.authservice.notification.MockNotificationClient;
import com.authservice.notification.PasswordResetLinkNotification;
import com.authservice.support.MutableClock;
import com.authservice.support.MutableClockConfiguration;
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
import java.util.Optional;
import java.util.UUID;

import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@ActiveProfiles("test")
class PasswordExpiryIT {
	private static final String OLD_PASSWORD = "correcthorse1";
	private static final String NEW_PASSWORD = "batterystaple2";
	private static final Duration MAX_PASSWORD_AGE = Duration.ofDays(180);
	private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(5);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private RegistrationService registrationService;

	@Autowired
	private ActivationService activationService;

	@Autowired
	private MockNotificationClient mockNotificationClient;

	@Autowired
	private MutableClock mutableClock;

	@Test
	void shouldRejectLogin_whenPasswordHasExpired() throws Exception {
		// given
		final String email = registerAndActivate();
		mutableClock.advance(MAX_PASSWORD_AGE);

		// when
		final ResultActions resultActions = login(email, OLD_PASSWORD);

		// then
		resultActions.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PASSWORD_EXPIRED"));
	}

	@Test
	void shouldAllowLoginAgain_whenExpiredPasswordWasReset() throws Exception {
		// given
		final String email = registerAndActivate();
		mutableClock.advance(MAX_PASSWORD_AGE);
		final String resetToken = requestResetAndGetToken(email);

		confirmReset(resetToken, NEW_PASSWORD).andExpect(status().isNoContent());

		// when
		final ResultActions result = login(email, NEW_PASSWORD);

		// then
		result.andExpect(status().isOk());
	}

	private String registerAndActivate() {
		final String email = "expiry-" + UUID.randomUUID() + "@example.com";
		registrationService.register(email, OLD_PASSWORD);

		final String activationToken = mockNotificationClient.sentNotifications().stream()
				.filter(ActivationLinkNotification.class::isInstance)
				.map(ActivationLinkNotification.class::cast)
				.filter(notification -> notification.email().equals(email))
				.findFirst()
				.orElseThrow().token();

		activationService.activate(activationToken);
		return email;
	}

	private String requestResetAndGetToken(final String email) throws Exception {
		mockMvc.perform(post("/api/v1/password-reset/requests").contentType(MediaType.APPLICATION_JSON).content("""
						{"email": "%s"}
						""".formatted(email)))
				.andExpect(status().isAccepted());

		return await()
				.atMost(ASYNC_TIMEOUT)
				.until(() -> resetLinkSentTo(email), Optional::isPresent).orElseThrow().token();
	}

	private Optional<PasswordResetLinkNotification> resetLinkSentTo(final String email) {
		return mockNotificationClient.sentNotifications().stream()
				.filter(PasswordResetLinkNotification.class::isInstance)
				.map(PasswordResetLinkNotification.class::cast)
				.filter(notification -> notification.email().equals(email))
				.findFirst();
	}

	private ResultActions confirmReset(final String resetToken, final String newPassword) throws Exception {
		return mockMvc.perform(post("/api/v1/password-reset/confirmation")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"token": "%s", "newPassword": "%s"}
						""".formatted(resetToken, newPassword))
		);
	}

	private ResultActions login(final String email, final String password) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(
						"""
								{"email": "%s", "password": "%s"}
								""".formatted(email, password)
				)
		);
	}
}
