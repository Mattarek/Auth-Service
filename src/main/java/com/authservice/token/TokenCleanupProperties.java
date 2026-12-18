package com.authservice.token;

import org.jspecify.annotations.NonNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "auth.tokens.cleanup")
public record TokenCleanupProperties(@NonNull Duration retention) {
}
