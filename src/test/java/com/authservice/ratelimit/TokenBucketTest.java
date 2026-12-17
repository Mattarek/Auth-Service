package com.authservice.ratelimit;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TokenBucketTest {
	private static final int CAPACITY = 3;
	private static final Duration REFILL_PERIOD = Duration.ofMinutes(1);
	private static final Duration TIME_PER_TOKEN = Duration.ofSeconds(20);
	private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

	private static TokenBucket emptyBucket() {
		final TokenBucket bucket = new TokenBucket(CAPACITY, REFILL_PERIOD, NOW);
		for (int i = 0; i < CAPACITY; i++) {
			bucket.tryConsume(NOW);
		}
		return bucket;
	}

	@Test
	void shouldAllowRequests_whenTokensAreAvailable() {
		// given
		final TokenBucket bucket = new TokenBucket(CAPACITY, REFILL_PERIOD, NOW);

		// when
		final RateLimitDecision first = bucket.tryConsume(NOW);
		final RateLimitDecision second = bucket.tryConsume(NOW);
		final RateLimitDecision third = bucket.tryConsume(NOW);

		// then
		assertThat(first.allowed()).isTrue();
		assertThat(second.allowed()).isTrue();
		assertThat(third.allowed()).isTrue();
	}

	@Test
	void shouldRejectWithRetryAfter_whenBucketIsEmpty() {
		// given
		final TokenBucket bucket = emptyBucket();

		// when
		final RateLimitDecision decision = bucket.tryConsume(NOW.plusSeconds(5));

		// then
		assertThat(decision.allowed()).isFalse();
		assertThat(decision.retryAfter()).isEqualTo(Duration.ofSeconds(15));
	}

	@Test
	void shouldAllowOneRequest_whenOneTokenWasRefilled() {
		// given
		final TokenBucket bucket = emptyBucket();
		final Instant afterOneToken = NOW.plus(TIME_PER_TOKEN);

		// when
		final RateLimitDecision refilled = bucket.tryConsume(afterOneToken);
		final RateLimitDecision next = bucket.tryConsume(afterOneToken);

		// then
		assertThat(refilled.allowed()).isTrue();
		assertThat(next.allowed()).isFalse();
	}

	@Test
	void shouldNotExceedCapacity_whenBucketWasIdleForLongTime() {
		// given
		final TokenBucket bucket = emptyBucket();
		final Instant muchLater = NOW.plus(Duration.ofHours(1));

		// when
		for (int i = 0; i < CAPACITY; i++) {
			assertThat(bucket.tryConsume(muchLater).allowed()).isTrue();
		}
		final RateLimitDecision overCapacity = bucket.tryConsume(muchLater);

		// then
		assertThat(overCapacity.allowed()).isFalse();
	}
}
