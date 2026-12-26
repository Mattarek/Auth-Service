package com.authservice.ratelimit;

import java.time.Duration;

record RateLimitDecision(boolean allowed, Duration retryAfter) {
	static RateLimitDecision allow() {
		return new RateLimitDecision(true, Duration.ZERO);
	}

	static RateLimitDecision reject(final Duration retryAfter) {
		return new RateLimitDecision(false, retryAfter);
	}
}
