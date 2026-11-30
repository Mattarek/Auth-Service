package com.authservice.account;

import com.authservice.TestcontainersConfiguration;
import com.authservice.notification.ActivationLinkNotification;
import com.authservice.notification.MockNotificationClient;
import com.authservice.notification.PasswordChangedNotification;
import com.authservice.support.MutableClock;
import com.authservice.support.MutableClockConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@ActiveProfiles("test")
class ChangePasswordIT {
	private static final String OLD_PASSWORD = "correcthorse1";
	private static final String NEW_PASSWORD = "batterystaple2";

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

	@BeforeEach
	void setUp() {
		notificationClient.clear();
	}

	@Test
	void shouldSwitchPasswordsAndRevokeEarlierTokens_whenPasswordIsChanged() throws Exception {
		// given
		registerAndActivate("change-it@example.com");
		final String oldToken = loginAndGetToken("change-it@example.com", OLD_PASSWORD);
		clock.advance(Duration.ofSeconds(1));

		// when
		final ResultActions result = changePassword(oldToken, OLD_PASSWORD, NEW_PASSWORD);

		// then
		result.andExpect(status().isNoContent());
		login("change-it@example.com", OLD_PASSWORD).andExpect(status().isUnauthorized());
		final String newToken = loginAndGetToken("change-it@example.com", NEW_PASSWORD);
		changePassword(oldToken, NEW_PASSWORD, "anotherpassword3")
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
		assertThat(newToken).isNotBlank();
		assertThat(notificationClient.sentNotifications())
				.containsExactly(new PasswordChangedNotification("change-it@example.com"));
	}

	@Test
	void shouldChangeNothing_whenCurrentPasswordIsWrong() throws Exception {
		// given
		registerAndActivate("wrong-current-it@example.com");
		final String token = loginAndGetToken("wrong-current-it@example.com", OLD_PASSWORD);

		// when
		final ResultActions result = changePassword(token, "wrong-password1", NEW_PASSWORD);

		// then
		result.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("CURRENT_PASSWORD_INCORRECT"));
		login("wrong-current-it@example.com", OLD_PASSWORD).andExpect(status().isOk());
		assertThat(notificationClient.sentNotifications()).isEmpty();
	}

	private void registerAndActivate(final String email) {
		registrationService.register(email, OLD_PASSWORD);
		final String token = notificationClient.sentNotifications().stream()
				.map(ActivationLinkNotification.class::cast)
				.findFirst()
				.orElseThrow()
				.token();
		activationService.activate(token);
		notificationClient.clear();
	}

	private String loginAndGetToken(final String email, final String password) throws Exception {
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

	private ResultActions changePassword(final String token, final String current, final String next) throws Exception {
		return mockMvc.perform(put("/api/v1/accounts/me/password")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"currentPassword": "%s", "newPassword": "%s"}
						""".formatted(current, next)));
	}
}
