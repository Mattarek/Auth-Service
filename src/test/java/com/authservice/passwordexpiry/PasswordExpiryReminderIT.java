package com.authservice.passwordexpiry;

import com.authservice.TestcontainersConfiguration;
import com.authservice.account.ActivationService;
import com.authservice.account.RegistrationService;
import com.authservice.notification.ActivationLinkNotification;
import com.authservice.notification.MockNotificationClient;
import com.authservice.notification.PasswordExpiryReminderNotification;
import com.authservice.passwordexpiry.PasswordExpiryService;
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
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@ActiveProfiles("test")
class PasswordExpiryReminderIT {
	private static final String OLD_PASSWORD = "correcthorse1";
	private static final String NEW_PASSWORD = "batterystaple2";
	private static final Duration MAX_PASSWORD_AGE = Duration.ofDays(180);
	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private RegistrationService registrationService;
	@Autowired
	private ActivationService activationService;
	@Autowired
	private PasswordExpiryService passwordExpiryService;
	@Autowired
	private MockNotificationClient notificationClient;
	@Autowired
	private MutableClock clock;

	@Test
	void shouldSendReminderWithoutLinkOnlyOnce_whenPasswordExpiresWithinThirtyDays() {
		// given
		final String email = registerAndActivate();
		clock.advance(MAX_PASSWORD_AGE.minus(Duration.ofDays(29)));
		// when
		passwordExpiryService.sendDueReminders();
		passwordExpiryService.sendDueReminders();
		// then
		final List<PasswordExpiryReminderNotification> reminders = remindersSentTo(email);
		assertThat(reminders).hasSize(1);
		assertThat(reminders.getFirst().token()).isNull();
	}

	@Test
	void shouldKeepEarlierLinkValid_whenLaterReminderContainsNewLink() throws Exception {
		// given
		final String email = registerAndActivate();
		clock.advance(MAX_PASSWORD_AGE.minus(Duration.ofDays(6)));
		passwordExpiryService.sendDueReminders();
		clock.advance(Duration.ofDays(4));
		passwordExpiryService.sendDueReminders();
		final List<PasswordExpiryReminderNotification> reminders = remindersSentTo(email);
		assertThat(reminders).hasSize(2);
		final String sevenDayLink = reminders.get(0).token();
		final String threeDayLink = reminders.get(1).token();
		// when
		final ResultActions result = confirmPasswordChange(sevenDayLink, NEW_PASSWORD);
		// then
		result.andExpect(status().isNoContent());
		login(email, NEW_PASSWORD).andExpect(status().isOk());
		confirmPasswordChange(threeDayLink, "anotherpassword3")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("TOKEN_INVALID"));
	}

	private String registerAndActivate() {
		final String email = "reminder-" + UUID.randomUUID() + "@example.com";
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

	private List<PasswordExpiryReminderNotification> remindersSentTo(final String email) {
		return notificationClient.sentNotifications().stream()
				.filter(PasswordExpiryReminderNotification.class::isInstance)
				.map(PasswordExpiryReminderNotification.class::cast)
				.filter(notification -> notification.email().equals(email))
				.toList();
	}

	private ResultActions confirmPasswordChange(final String token, final String newPassword) throws Exception {
		return mockMvc.perform(post("/api/v1/password-expiry/confirmation")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"token": "%s", "newPassword": "%s"}
						""".formatted(token, newPassword)));
	}

	private ResultActions login(final String email, final String password) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"email": "%s", "password": "%s"}
						""".formatted(email, password)));
	}
}