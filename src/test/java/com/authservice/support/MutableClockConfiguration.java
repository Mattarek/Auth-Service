package com.authservice.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@TestConfiguration(proxyBeanMethods = false)
public class MutableClockConfiguration {
	@Bean
	@Primary
	MutableClock mutableClock() {
		// PostgreSQL stores timestamps with microsecond precision - start at a value the database can hold exactly
		return new MutableClock(Instant.now().truncatedTo(ChronoUnit.MICROS));
	}
}
