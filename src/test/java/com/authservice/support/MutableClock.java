package com.authservice.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

public class MutableClock extends Clock {
	private final AtomicReference<Instant> current;

	public MutableClock(final Instant start) {
		current = new AtomicReference<>(start);
	}

	public void advance(final Duration duration) {
		current.updateAndGet(instant -> instant.plus(duration));
	}

	@Override
	public Instant instant() {
		return current.get();
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(final ZoneId zone) {
		throw new UnsupportedOperationException("MutableClock always uses UTC");
	}
}