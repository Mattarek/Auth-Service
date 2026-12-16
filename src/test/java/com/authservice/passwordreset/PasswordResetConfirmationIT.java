package com.authservice.passwordreset;

import com.authservice.TestcontainersConfiguration;
import com.authservice.account.ActivationService;
import com.authservice.account.RegistrationService;
import com.authservice.notification.ActivationLinkNotification;
import com.authservice.notification.MockNotificationClient;
import com.authservice.notification.PasswordChangedNotification;
import com.authservice.notification.PasswordResetLinkNotification;
import com.authservice.support.MutableClock;
import com.authservice.support.MutableClockConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@ActiveProfiles("test")
class PasswordResetConfirmationIT {
	private static final String OLD_PASSWORD = "correcthorse1";
	private static final String NEW_PASSWORD = "batterystaple2";
	private static final Duration ASYNC_TIMEOUT = Duration.ofSeconds(5);

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private RegistrationService registrationService;

	@Autowired
	private ActivationService activationService;

	@Autowired
	private MockNotificationClient notificationClient;

	@Autowired
	private MutableClock clock;

	@Test
	void shouldSetNewPasswordAndRevokeEarlierTokens_whenResetTokenIsValid() throws Exception {
		// given
		final String email = registerAndActivate();
		final String accessToken = loginAndGetAccessToken(email, OLD_PASSWORD);
		final String resetToken = requestResetAndGetToken(email);
		clock.advance(Duration.ofSeconds(1));

		// when
		final ResultActions result = confirmReset(resetToken, NEW_PASSWORD);

		// then
		result.andExpect(status().isNoContent())
				.andExpect(content().string(""));
		login(email, OLD_PASSWORD).andExpect(status().isUnauthorized());
		login(email, NEW_PASSWORD).andExpect(status().isOk());
		changePassword(accessToken, NEW_PASSWORD, "anotherpassword3")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
		assertThat(notificationClient.sentNotifications()).contains(new PasswordChangedNotification(email));
	}

	@Test
	void shouldRejectToken_whenItWasAlreadyUsed() throws Exception {
		// given
		final String email = registerAndActivate();
		final String resetToken = requestResetAndGetToken(email);
		confirmReset(resetToken, NEW_PASSWORD).andExpect(status().isNoContent());

		// when
		final ResultActions result = confirmReset(resetToken, "anotherpassword3");

		// then
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("TOKEN_INVALID"));
		login(email, NEW_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void shouldRejectToken_whenItHasExpired() throws Exception {
		// given
		final String email = registerAndActivate();
		final String resetToken = requestResetAndGetToken(email);
		clock.advance(Duration.ofMinutes(31));

		// when
		final ResultActions result = confirmReset(resetToken, NEW_PASSWORD);

		// then
		result.andExpect(status().isGone())
				.andExpect(jsonPath("$.code").value("TOKEN_EXPIRED"));
		login(email, OLD_PASSWORD).andExpect(status().isOk());
	}

	@Test
	void shouldKeepTokenUsable_whenNewPasswordViolatesPolicy() throws Exception {
		// given
		final String email = registerAndActivate();
		final String resetToken = requestResetAndGetToken(email);

		// when
		final ResultActions result = confirmReset(resetToken, "short");

		// then
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[0].field").value("newPassword"));
		confirmReset(resetToken, NEW_PASSWORD).andExpect(status().isNoContent());
	}

	@Test
	void shouldReturnValidationError_whenTokenIsBlank() throws Exception {
		// when
		final ResultActions result = confirmReset(" ", NEW_PASSWORD);

		// then
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[0].field").value("token"));
	}

	private String registerAndActivate() {
		final String email = "confirm-" + UUID.randomUUID() + "@example.com";
		registrationService.register(email, OLD_PASSWORD);
		final String activationToken = notificationClient.sentNotifications().stream()
				.filter(ActivationLinkNotification.class::isInstance)
				.map(ActivationLinkNotification.class::cast)
				.filter(notification -> notification.email().equals(email))
				.findFirst()
				.orElseThrow()
				.token();
		activationService.activate(activationToken);
		return email;
	}

	private String requestResetAndGetToken(final String email) throws Exception {
		mockMvc.perform(post("/api/v1/password-reset/requests")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email": "%s"}
								""".formatted(email)))
				.andExpect(status().isAccepted());
		return await().atMost(ASYNC_TIMEOUT)
				.until(() -> resetLinkSentTo(email), Optional::isPresent)
				.orElseThrow()
				.token();
	}

	private Optional<PasswordResetLinkNotification> resetLinkSentTo(final String email) {
		return notificationClient.sentNotifications().stream()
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
						""".formatted(resetToken, newPassword)));
	}

	private String loginAndGetAccessToken(final String email, final String password) throws Exception {
		final String body = login(email, password)
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private ResultActions login(final String email, final String password) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email": "%s", "password": "%s"}
						""".formatted(email, password)));
	}

	private ResultActions changePassword(final String accessToken, final String current, final String next)
			throws Exception {
		return mockMvc.perform(put("/api/v1/accounts/me/password")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"currentPassword": "%s", "newPassword": "%s"}
						""".formatted(current, next)));
	}
}
