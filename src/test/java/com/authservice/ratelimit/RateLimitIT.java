package com.authservice.ratelimit;

import com.authservice.TestcontainersConfiguration;
import com.authservice.support.MutableClock;
import com.authservice.support.MutableClockConfiguration;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"auth.rate-limit.capacity=2",
		"auth.rate-limit.refill-period=1m"
})
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, MutableClockConfiguration.class})
@ActiveProfiles("test")
class RateLimitIT {
	private static final String LOGIN_URL = "/api/v1/auth/login";
	private static final String RESET_REQUEST_URL = "/api/v1/password-reset/requests";
	private static final String LOGIN_BODY = """
			{"email": "rate-limit-it@example.com", "password": "WrongPassword123"}
			""";
	private static final String RESET_REQUEST_BODY = """
			{"email": "rate-limit-it@example.com"}
			""";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MutableClock clock;

	@Test
	void shouldReturnTooManyRequests_whenClientExceedsLimit() throws Exception {
		// given
		final String clientIp = "203.0.113.1";
		postAs(clientIp, LOGIN_URL, LOGIN_BODY);
		postAs(clientIp, LOGIN_URL, LOGIN_BODY);

		// when
		final ResultActions result = postAs(clientIp, LOGIN_URL, LOGIN_BODY);

		// then
		result.andExpect(status().isTooManyRequests())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(header().string(HttpHeaders.RETRY_AFTER, "30"))
				.andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
	}

	@Test
	void shouldNotLimitOtherClient_whenOneClientIsLimited() throws Exception {
		// given
		final String limitedIp = "203.0.113.2";
		postAs(limitedIp, LOGIN_URL, LOGIN_BODY);
		postAs(limitedIp, LOGIN_URL, LOGIN_BODY);

		// when
		final ResultActions result = postAs("203.0.113.3", LOGIN_URL, LOGIN_BODY);

		// then
		result.andExpect(status().isUnauthorized());
	}

	@Test
	void shouldNotLimitOtherEndpoint_whenClientIsLimitedOnLogin() throws Exception {
		// given
		final String clientIp = "203.0.113.4";
		postAs(clientIp, LOGIN_URL, LOGIN_BODY);
		postAs(clientIp, LOGIN_URL, LOGIN_BODY);

		// when
		final ResultActions result = postAs(clientIp, RESET_REQUEST_URL, RESET_REQUEST_BODY);

		// then
		result.andExpect(status().isAccepted());
	}

	@Test
	void shouldAllowRequestAgain_whenTokenWasRefilled() throws Exception {
		// given
		final String clientIp = "203.0.113.5";
		postAs(clientIp, LOGIN_URL, LOGIN_BODY);
		postAs(clientIp, LOGIN_URL, LOGIN_BODY);
		clock.advance(Duration.ofSeconds(30));

		// when
		final ResultActions result = postAs(clientIp, LOGIN_URL, LOGIN_BODY);

		// then
		result.andExpect(status().isUnauthorized());
	}

	private ResultActions postAs(final String clientIp, final String url, final String body) throws Exception {
		return mockMvc.perform(post(url)
				.with(request -> {
					request.setRemoteAddr(clientIp);
					return request;
				})
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}
}
