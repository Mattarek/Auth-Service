package com.authservice.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Instant;

@TestConfiguration(proxyBeanMethods = false)
public class MutableClockConfiguration {
	@Bean
	@Primary
	MutableClock mutableClock() {
		return new MutableClock(Instant.now());
	}
}
