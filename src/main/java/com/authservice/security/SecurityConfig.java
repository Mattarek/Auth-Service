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
										PublicEndpoints.POST_PATHS.toArray(String[]::new)
								)
								.permitAll()
								.requestMatchers(
										HttpMethod.GET,
										PublicEndpoints.GET_PATHS.toArray(String[]::new)
								)
								.permitAll()
								.requestMatchers(
										HttpMethod.GET,
										PublicEndpoints.DOCUMENTATION_PATHS.toArray(String[]::new)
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
