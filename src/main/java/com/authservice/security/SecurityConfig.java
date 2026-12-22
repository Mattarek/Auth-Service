package com.authservice.security;

import com.authservice.account.Role;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {
	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	// maps the "roles" claim (["ADMIN"]) to Spring Security authorities (ROLE_ADMIN), so hasRole("ADMIN") works
	@Bean
	JwtAuthenticationConverter jwtAuthenticationConverter() {
		final JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
		authoritiesConverter.setAuthoritiesClaimName(AccessTokenIssuer.ROLES_CLAIM);
		authoritiesConverter.setAuthorityPrefix("ROLE_");

		final JwtAuthenticationConverter authenticationConverter = new JwtAuthenticationConverter();
		authenticationConverter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
		return authenticationConverter;
	}

	@Bean
	SecurityFilterChain securityFilterChain(final HttpSecurity httpSecurity,
											final ProblemDetailsSecurityErrorHandler problemDetailsSecurityErrorHandler,
											final JwtAuthenticationConverter jwtAuthenticationConverter) {
		return httpSecurity
				.csrf(AbstractHttpConfigurer::disable)
				.httpBasic(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(
						// actuator lives on the internal management port: probes and scraping are open, the rest is ADMIN-only
						auth -> auth.requestMatchers(EndpointRequest.to("health", "prometheus"))
								.permitAll()
								.requestMatchers(EndpointRequest.toAnyEndpoint())
								.hasRole(Role.ADMIN.name())
								.requestMatchers(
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
						.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
						.authenticationEntryPoint(problemDetailsSecurityErrorHandler)
						.accessDeniedHandler(problemDetailsSecurityErrorHandler))
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint(problemDetailsSecurityErrorHandler)
						.accessDeniedHandler(problemDetailsSecurityErrorHandler))
				.build();
	}
}
