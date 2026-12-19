package com.authservice.account;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "auth.password-expiry")
public record PasswordExpiryProperties(@NotNull Duration maxAge) {
}