package com.authservice.auth;

import com.authservice.common.error.ErrorCode;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
@RequiredArgsConstructor
class LoginMetrics {
	static final String LOGIN_ATTEMPTS = "auth.login.attempts";
	static final String OUTCOME_TAG = "outcome";
	static final String SUCCESS = "success";

	private final MeterRegistry meterRegistry;

	void recordSuccess() {
		loginAttempts(SUCCESS).increment();
	}

	void recordFailure(final ErrorCode reason) {
		loginAttempts(reason.name().toLowerCase(Locale.ROOT)).increment();
	}

	// tag values come from a fixed set (success + ErrorCode names), never from user input such as the email
	private Counter loginAttempts(final String outcome) {
		return Counter.builder(LOGIN_ATTEMPTS)
				.description("Login attempts by outcome")
				.tag(OUTCOME_TAG, outcome)
				.register(meterRegistry);
	}
}
