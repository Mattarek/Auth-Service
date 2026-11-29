package com.authservice.auth;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "auth.login")
public record LoginProperties(@Min(1) int maxFailedAttempts, @NotNull Duration lockDuration) {
}
