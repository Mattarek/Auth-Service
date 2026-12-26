package com.authservice.account;

import com.authservice.notification.ActivationLinkNotification;
import com.authservice.notification.NotificationClient;
import com.authservice.notification.NotificationMetrics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ActivationLinkSenderTest {
	private static final ActivationTokenIssuedEvent EVENT =
			new ActivationTokenIssuedEvent(UUID.randomUUID(), "jan@example.com", "raw-token");

	@Mock
	private NotificationClient notificationClient;

	@Mock
	private NotificationMetrics notificationMetrics;

	private ActivationLinkSender activationLinkSender;

	@BeforeEach
	void setUp() {
		activationLinkSender = new ActivationLinkSender(notificationClient, notificationMetrics);
	}

	@Test
	void shouldCountFailureAndSwallowException_whenNotificationClientFails() {
		// given
		doThrow(new IllegalStateException("smtp down")).when(notificationClient).send(any());

		// when / then
		assertThatCode(() -> activationLinkSender.onActivationTokenIssued(EVENT)).doesNotThrowAnyException();
		verify(notificationMetrics).recordFailure(new ActivationLinkNotification("jan@example.com", "raw-token"));
	}

	@Test
	void shouldNotCountFailure_whenNotificationIsSent() {
		// when
		activationLinkSender.onActivationTokenIssued(EVENT);

		// then
		verify(notificationClient).send(new ActivationLinkNotification("jan@example.com", "raw-token"));
		verifyNoInteractions(notificationMetrics);
	}
}
