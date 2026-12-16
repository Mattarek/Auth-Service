package com.authservice.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	SecurityFilterChain securityFilterChain(final HttpSecurity httpSecurity,
											final ProblemDetailsSecurityErrorHandler problemDetailsSecurityErrorHandler) {
		return httpSecurity
				.csrf(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(
						auth -> auth.requestMatchers(
										HttpMethod.POST,
										"/api/v1/accounts",
										"/api/v1/accounts/activation",
										"/api/v1/accounts/activation/resend",
										"/api/v1/auth/login",
										"/api/v1/password-reset/requests",
										"/api/v1/password-reset/confirmation"
								)
								.permitAll()
								.requestMatchers(
										HttpMethod.PUT,
										"/api/v1/accounts/me/password"
								)
								.authenticated()
								.anyRequest()
								.denyAll()
				)
				.oauth2ResourceServer(oauth2 -> oauth2
						.jwt(Customizer.withDefaults())
						.authenticationEntryPoint(problemDetailsSecurityErrorHandler)
						.accessDeniedHandler(problemDetailsSecurityErrorHandler))
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(problemDetailsSecurityErrorHandler)
						.accessDeniedHandler(problemDetailsSecurityErrorHandler))
				.build();
	}
}
