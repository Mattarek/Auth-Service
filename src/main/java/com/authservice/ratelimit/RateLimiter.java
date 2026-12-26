package com.authservice.ratelimit;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

@Component
class RateLimiter {
	private final RateLimitProperties rateLimitProperties;
	private final Clock clock;
	private final Cache<String, TokenBucket> buckets;

	RateLimiter(final RateLimitProperties rateLimitProperties, final Clock clock) {
		this.rateLimitProperties = rateLimitProperties;
		this.clock = clock;
		buckets = Caffeine.newBuilder()
				.expireAfterAccess(rateLimitProperties.refillPeriod())
				.maximumSize(rateLimitProperties.maxTrackedClients())
				.build();
	}

	RateLimitDecision tryAcquire(final String clientKey) {
		final Instant now = clock.instant();
		final TokenBucket bucket = buckets.get(
				clientKey,
				key -> new TokenBucket(rateLimitProperties.capacity(), rateLimitProperties.refillPeriod(), now)
		);
		return bucket.tryConsume(now);
	}
}
