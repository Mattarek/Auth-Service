package com.authservice.account;

import com.authservice.common.error.BusinessException;
import com.authservice.common.error.ErrorCode;
import com.authservice.common.error.FieldValidationException;
import com.authservice.common.error.FieldViolation;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PasswordChangeServiceTest {
	private static final Instant REGISTERED_AT = Instant.parse("2026-11-01T10:00:00Z");
	private static final Instant NOW = Instant.parse("2026-11-30T10:00:00Z");
	private static final UUID ACCOUNT_ID = UUID.fromString("0193a3c2-7b1e-7cc0-9b0a-1f2e3d4c5b6a");
	private static final String EMAIL = "jan@example.com";
	private static final String CURRENT_PASSWORD = "correcthorse1";
	private static final String NEW_PASSWORD = "batterystaple2";
	private static final String CURRENT_HASH = "current-hash";

	@Mock
	private AccountRepository accountRepository;

	@Mock
	private PasswordPolicy passwordPolicy;

	@Mock
	private PasswordEncoder passwordEncoder;

	@Mock
	private ApplicationEventPublisher eventPublisher;

	private MeterRegistry meterRegistry;
	private PasswordChangeService passwordChangeService;
	private Account account;

	@BeforeEach
	void setUp() {
		meterRegistry = new SimpleMeterRegistry();
		passwordChangeService = new PasswordChangeService(
				accountRepository,
				passwordPolicy,
				passwordEncoder,
				eventPublisher,
				Clock.fixed(NOW, ZoneOffset.UTC),
				new AccountMetrics(meterRegistry)
		);
		account = Account.register(EMAIL, CURRENT_HASH, REGISTERED_AT);
		when(accountRepository.findById(ACCOUNT_ID)).thenReturn(Optional.of(account));
	}

	@Test
	void shouldChangePasswordAndPublishEvent_whenCurrentPasswordIsCorrectAndNewOneIsValid() {
		// given
		when(passwordEncoder.matches(CURRENT_PASSWORD, CURRENT_HASH)).thenReturn(true);
		when(passwordPolicy.validate(NEW_PASSWORD, EMAIL)).thenReturn(List.of());
		when(passwordEncoder.matches(NEW_PASSWORD, CURRENT_HASH)).thenReturn(false);
		when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn("new-hash");

		// when
		passwordChangeService.changePassword(ACCOUNT_ID, CURRENT_PASSWORD, NEW_PASSWORD);

		// then
		assertThat(account.getPasswordHash()).isEqualTo("new-hash");
		assertThat(account.getPasswordChangedAt()).isEqualTo(NOW);
		verify(eventPublisher).publishEvent(any(PasswordChangedEvent.class));
	}

	@Test
	void shouldCountPasswordChangeByType_whenPasswordIsChanged() {
		// given
		when(passwordEncoder.matches(CURRENT_PASSWORD, CURRENT_HASH)).thenReturn(true);
		when(passwordPolicy.validate(NEW_PASSWORD, EMAIL)).thenReturn(List.of());
		when(passwordEncoder.matches(NEW_PASSWORD, CURRENT_HASH)).thenReturn(false);
		when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn("new-hash");

		// when
		passwordChangeService.changePassword(ACCOUNT_ID, CURRENT_PASSWORD, NEW_PASSWORD);

		// then
		assertThat(passwordChanges("change")).isEqualTo(1.0);
	}

	@Test
	void shouldNotCountPasswordChange_whenCurrentPasswordIsWrong() {
		// given
		when(passwordEncoder.matches("wrong-password1", CURRENT_HASH)).thenReturn(false);

		// when
		catchThrowableOfType(BusinessException.class,
				() -> passwordChangeService.changePassword(ACCOUNT_ID, "wrong-password1", NEW_PASSWORD));

		// then
		assertThat(meterRegistry.find(AccountMetrics.PASSWORD_CHANGES).counter()).isNull();
	}

	@Test
	void shouldChangeNothing_whenCurrentPasswordIsWrong() {
		// given
		when(passwordEncoder.matches("wrong-password1", CURRENT_HASH)).thenReturn(false);

		// when
		final BusinessException exception = catchThrowableOfType(BusinessException.class,
				() -> passwordChangeService.changePassword(ACCOUNT_ID, "wrong-password1", NEW_PASSWORD));

		// then
		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CURRENT_PASSWORD_INCORRECT);
		assertThat(account.getPasswordHash()).isEqualTo(CURRENT_HASH);
		verifyNoInteractions(eventPublisher);
	}

	@Test
	void shouldRejectWithFieldError_whenNewPasswordViolatesPolicy() {
		// given
		when(passwordEncoder.matches(CURRENT_PASSWORD, CURRENT_HASH)).thenReturn(true);
		when(passwordPolicy.validate("short", EMAIL)).thenReturn(List.of("must be between 12 and 128 characters"));
		when(passwordEncoder.matches("short", CURRENT_HASH)).thenReturn(false);

		// when
		final FieldValidationException exception = catchThrowableOfType(FieldValidationException.class,
				() -> passwordChangeService.changePassword(ACCOUNT_ID, CURRENT_PASSWORD, "short"));

		// then
		assertThat(exception.getViolations())
				.containsExactly(new FieldViolation("newPassword", "must be between 12 and 128 characters"));
	}

	@Test
	void shouldRejectWithFieldError_whenNewPasswordEqualsCurrentOne() {
		// given
		when(passwordEncoder.matches(CURRENT_PASSWORD, CURRENT_HASH)).thenReturn(true);
		when(passwordPolicy.validate(CURRENT_PASSWORD, EMAIL)).thenReturn(List.of());

		// when
		final FieldValidationException exception = catchThrowableOfType(FieldValidationException.class,
				() -> passwordChangeService.changePassword(ACCOUNT_ID, CURRENT_PASSWORD, CURRENT_PASSWORD));

		// then
		assertThat(exception.getViolations())
				.containsExactly(new FieldViolation("newPassword", "must be different from the current password"));
		verifyNoInteractions(eventPublisher);
	}

	private double passwordChanges(final String type) {
		return meterRegistry.get(AccountMetrics.PASSWORD_CHANGES).tag(AccountMetrics.TYPE_TAG, type).counter().count();
	}
}
