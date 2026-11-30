package com.authservice.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

@Component
class ProblemDetailsSecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {
	private final HandlerExceptionResolver handlerExceptionResolver;

	ProblemDetailsSecurityErrorHandler(
			@Qualifier("handlerExceptionResolver") final HandlerExceptionResolver handlerExceptionResolver
	) {
		this.handlerExceptionResolver = handlerExceptionResolver;
	}

	@Override
	public void commence(
			final HttpServletRequest request,
			final HttpServletResponse response,
			final AuthenticationException authException
	) {
		handlerExceptionResolver.resolveException(request, response, null, authException);
	}

	@Override
	public void handle(
			final HttpServletRequest request,
			final HttpServletResponse response,
			final AccessDeniedException accessDeniedException
	) {
		handlerExceptionResolver.resolveException(request, response, null, accessDeniedException);
	}
}
