package com.authservice.common.error;

import lombok.Getter;

import java.time.Duration;

@Getter
public class RateLimitExceededException extends BusinessException {
	private final Duration retryAfter;

	public RateLimitExceededException(final Duration retryAfter) {
		super(ErrorCode.RATE_LIMIT_EXCEEDED, "Too many requests, try again later");
		this.retryAfter = retryAfter;
	}
}
