package com.authservice.auth;

import com.authservice.TestcontainersConfiguration;
import com.authservice.account.Account;
import com.authservice.account.ActivationService;
import com.authservice.account.RegistrationService;
import com.authservice.notification.ActivationLinkNotification;
import com.authservice.notification.MockNotificationClient;
import com.authservice.support.MutableClock;
import com.authservice.support.MutableClockConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@ActiveProfiles("test")
class LoginIT {
	private static final String PASSWORD = "correcthorse1";
	private static final String WRONG_PASSWORD = "wrong-password1";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private RegistrationService registrationService;

	@Autowired
	private ActivationService activationService;

	@Autowired
	private MockNotificationClient notificationClient;

	@Autowired
	private JwtDecoder jwtDecoder;

	@Autowired
	private MutableClock clock;

	@BeforeEach
	void setUp() {
		notificationClient.clear();
	}

	@Test
	void shouldIssueValidJwt_whenRegisteredAndActivatedUserLogsIn() throws Exception {
		// given
		final Account account = registerAndActivate("login-it@example.com");

		// when
		final ResultActions result = login("login-it@example.com", PASSWORD);

		// then
		result.andExpect(status().isOk())
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresIn").value(900));
		final String accessToken = JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.accessToken");
		final Jwt jwt = jwtDecoder.decode(accessToken);
		assertThat(jwt.getSubject()).isEqualTo(account.getId().toString());
	}

	@Test
	void shouldRejectWithAccountNotActivated_whenAccountIsPending() throws Exception {
		// given
		registrationService.register("pending-login-it@example.com", PASSWORD);

		// when
		final ResultActions result = login("pending-login-it@example.com", PASSWORD);

		// then
		result.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ACCOUNT_NOT_ACTIVATED"));
	}

	@Test
	void shouldReturnSameErrorForUnknownEmailAndWrongPassword() throws Exception {
		// given
		registerAndActivate("same-error-it@example.com");

		// when
		final ResultActions wrongPassword = login("same-error-it@example.com", WRONG_PASSWORD);
		final ResultActions unknownEmail = login("nobody-login-it@example.com", PASSWORD);

		// then
		wrongPassword.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
		unknownEmail.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
	}

	@Test
	void shouldLockAfterFiveFailuresAndUnlockAfterLockDuration() throws Exception {
		// given
		registerAndActivate("lock-it@example.com");
		for (int attempt = 0; attempt < 5; attempt++) {
			login("lock-it@example.com", WRONG_PASSWORD).andExpect(status().isUnauthorized());
		}

		// when
		final ResultActions whileLocked = login("lock-it@example.com", PASSWORD);
		clock.advance(Duration.ofMinutes(15));
		final ResultActions afterLock = login("lock-it@example.com", PASSWORD);

		// then
		whileLocked.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
		afterLock.andExpect(status().isOk());
	}

	private Account registerAndActivate(final String email) {
		final Account account = registrationService.register(email, PASSWORD);
		final String token = notificationClient.sentNotifications().stream()
				.map(ActivationLinkNotification.class::cast)
				.findFirst()
				.orElseThrow()
				.token();
		activationService.activate(token);
		notificationClient.clear();
		return account;
	}

	private ResultActions login(final String email, final String password) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email": "%s", "password": "%s"}
						""".formatted(email, password)));
	}
}
