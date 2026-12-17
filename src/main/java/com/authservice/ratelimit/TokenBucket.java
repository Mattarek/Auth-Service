package com.authservice.ratelimit;

import java.time.Duration;
import java.time.Instant;

final class TokenBucket {
	private final long capacity;
	private final long nanosPerToken;
	private long availableTokens;
	private Instant lastRefillAt;

	TokenBucket(final int capacity, final Duration refillPeriod, final Instant now) {
		this.capacity = capacity;
		nanosPerToken = refillPeriod.toNanos() / capacity;
		availableTokens = capacity;
		lastRefillAt = now;
	}

	synchronized RateLimitDecision tryConsume(final Instant now) {
		refill(now);
		if (availableTokens > 0) {
			availableTokens--;
			return RateLimitDecision.allow();
		}

		final long nanosSinceLastRefill = Duration.between(lastRefillAt, now).toNanos();
		return RateLimitDecision.reject(Duration.ofNanos(nanosPerToken - nanosSinceLastRefill));
	}

	private void refill(final Instant now) {
		if (availableTokens == capacity) {
			lastRefillAt = now;
			return;
		}
		final long elapsedNanos = Duration.between(lastRefillAt, now).toNanos();
		final long newTokens = elapsedNanos / nanosPerToken;
		if (newTokens <= 0) {
			return;
		}
		availableTokens = Math.min(capacity, availableTokens + newTokens);
		lastRefillAt = lastRefillAt.plusNanos(newTokens * nanosPerToken);
	}
}
