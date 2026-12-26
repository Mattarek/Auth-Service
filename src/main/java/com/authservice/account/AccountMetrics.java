package com.authservice.account;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
@RequiredArgsConstructor
class AccountMetrics {
	static final String REGISTRATIONS = "auth.registrations";
	static final String PASSWORD_CHANGES = "auth.password.changes";
	static final String TYPE_TAG = "type";

	private final MeterRegistry meterRegistry;

	void recordRegistration() {
		Counter.builder(REGISTRATIONS)
				.description("Successfully registered accounts")
				.register(meterRegistry)
				.increment();
	}

	// tag values come from the PasswordChangeType enum, so the number of time series stays fixed
	void recordPasswordChange(final PasswordChangeType type) {
		Counter.builder(PASSWORD_CHANGES)
				.description("Successful password changes by type")
				.tag(TYPE_TAG, type.name().toLowerCase(Locale.ROOT))
				.register(meterRegistry)
				.increment();
	}
}
