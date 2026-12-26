package com.authservice.account;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

@Validated
@ConfigurationProperties(prefix = "auth.password-expiry")
public record PasswordExpiryProperties(
		@NotNull Duration maxAge,
		@NotEmpty List<@Positive Integer> reminderDays,
		@Positive int linkFromDays
) {
}