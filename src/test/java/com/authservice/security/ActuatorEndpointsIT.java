package com.authservice.security;

import com.authservice.TestcontainersConfiguration;
import com.authservice.account.Account;
import com.authservice.account.RegistrationService;
import com.authservice.account.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

// real HTTP: the management port is a separate embedded server, MockMvc cannot reach it
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "management.server.port=0")
// tests disable metric exporters by default; this brings back the Prometheus registry and endpoint
@AutoConfigureMetrics
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class ActuatorEndpointsIT {
	private static final String PASSWORD = "correcthorse1";

	@LocalServerPort
	private int serverPort;

	@LocalManagementPort
	private int managementPort;

	@Autowired
	private RegistrationService registrationService;

	@Autowired
	private AccessTokenIssuer accessTokenIssuer;

	private RestTestClient management;
	private RestTestClient api;

	@BeforeEach
	void setUp() {
		management = RestTestClient.bindToServer().baseUrl("http://localhost:" + managementPort).build();
		api = RestTestClient.bindToServer().baseUrl("http://localhost:" + serverPort).build();
	}

	private String bearerTokenFor(final Role role) {
		final Account account = registrationService.register("actuator-" + UUID.randomUUID() + "@example.com", PASSWORD);
		return "Bearer " + accessTokenIssuer.issue(account.getId(), role, Instant.now()).value();
	}

	@Test
	void shouldExposeOnlyAllowedEndpoints_whenAdminListsActuator() {
		// given
		final String adminToken = bearerTokenFor(Role.ADMIN);

		// when / then
		management.get().uri("/actuator").header(HttpHeaders.AUTHORIZATION, adminToken).exchange()
				.expectStatus().isOk().expectBody()
				.jsonPath("$._links.health").exists()
				.jsonPath("$._links.prometheus").exists()
				.jsonPath("$._links.heapdump").doesNotExist()
				.jsonPath("$._links.env").doesNotExist()
				.jsonPath("$._links.configprops").doesNotExist()
				.jsonPath("$._links.loggers").doesNotExist();
	}

	@Test
	void shouldReportUp_whenLivenessAndReadinessProbesAreRequested() {
		// when / then
		management.get().uri("/actuator/health/liveness").exchange()
				.expectStatus().isOk()
				.expectBody().jsonPath("$.status").isEqualTo("UP");
		management.get().uri("/actuator/health/readiness").exchange()
				.expectStatus().isOk()
				.expectBody().jsonPath("$.status").isEqualTo("UP");
	}

	@Test
	void shouldHideHealthDetails_whenCallerIsAnonymous() {
		// when / then
		management.get().uri("/actuator/health").exchange()
				.expectStatus().isOk()
				.expectBody()
				.jsonPath("$.status").isEqualTo("UP")
				.jsonPath("$.components").doesNotExist();
	}

	@Test
	void shouldShowHealthDetails_whenCallerIsAdmin() {
		// given
		final String adminToken = bearerTokenFor(Role.ADMIN);

		// when / then
		management.get().uri("/actuator/health").header(HttpHeaders.AUTHORIZATION, adminToken).exchange()
				.expectStatus().isOk()
				.expectBody().jsonPath("$.components.db.status").isEqualTo("UP");
	}

	@Test
	void shouldExposeLoginMetricsForPrometheus_whenLoginFailed() {
		// given
		api.post().uri("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.body("""
						{"email": "nobody-%s@example.com", "password": "wrongpassword1"}
						""".formatted(UUID.randomUUID()))
				.exchange()
				.expectStatus().isUnauthorized();

		// when
		final String scrape = management.get().uri("/actuator/prometheus").exchange()
				.expectStatus().isOk()
				.expectBody(String.class).returnResult().getResponseBody();

		// then
		assertThat(scrape).contains("auth_login_attempts_total{application=\"auth-service\",outcome=\"invalid_credentials\"}");
	}

	@Test
	void shouldExposeRegistrationMetricForPrometheus_whenAccountIsRegistered() {
		// given
		api.post().uri("/api/v1/accounts")
				.contentType(MediaType.APPLICATION_JSON)
				.body("""
						{"email": "metrics-%s@example.com", "password": "%s"}
						""".formatted(UUID.randomUUID(), PASSWORD))
				.exchange()
				.expectStatus().isCreated();

		// when
		final String scrape = management.get().uri("/actuator/prometheus").exchange()
				.expectStatus().isOk()
				.expectBody(String.class).returnResult().getResponseBody();

		// then
		assertThat(scrape).contains("auth_registrations_total{application=\"auth-service\"}");
	}

	@Test
	void shouldRequireAdmin_whenOtherActuatorEndpointIsRequested() {
		// given
		final String userToken = bearerTokenFor(Role.USER);
		final String adminToken = bearerTokenFor(Role.ADMIN);

		// when / then
		management.get().uri("/actuator/metrics").exchange()
				.expectStatus().isUnauthorized();
		management.get().uri("/actuator/metrics").header(HttpHeaders.AUTHORIZATION, userToken).exchange()
				.expectStatus().isForbidden();
		management.get().uri("/actuator/metrics").header(HttpHeaders.AUTHORIZATION, adminToken).exchange()
				.expectStatus().isOk();
	}

	@Test
	void shouldRejectActuatorPath_whenRequestedOnPublicPort() {
		// when / then: actuator is not mapped on the public port, so the path falls through to denyAll
		api.get().uri("/actuator/health").exchange()
				.expectStatus().isUnauthorized();
	}
}
