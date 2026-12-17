package com.authservice.ratelimit;

import com.authservice.common.error.RateLimitExceededException;
import com.authservice.security.PublicEndpoints;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;

@Component
class RateLimitFilter extends OncePerRequestFilter {
	private final RateLimiter rateLimiter;
	private final HandlerExceptionResolver handlerExceptionResolver;

	RateLimitFilter(
			final RateLimiter rateLimiter,
			@Qualifier("handlerExceptionResolver") final HandlerExceptionResolver handlerExceptionResolver
	) {
		this.rateLimiter = rateLimiter;
		this.handlerExceptionResolver = handlerExceptionResolver;
	}

	@Override
	protected boolean shouldNotFilter(final @NonNull HttpServletRequest request) {
		return !HttpMethod.POST.matches(request.getMethod())
				|| !PublicEndpoints.POST_PATHS.contains(request.getRequestURI());
	}

	@Override
	protected void doFilterInternal(
			final @NonNull HttpServletRequest request,
			final @NonNull HttpServletResponse response,
			final @NonNull FilterChain filterChain
	) throws ServletException, IOException {
		final String clientKey = request.getRemoteAddr() + " " + request.getRequestURI();
		final RateLimitDecision decision = rateLimiter.tryAcquire(clientKey);
		if (decision.allowed()) {
			filterChain.doFilter(request, response);
			return;
		}
		handlerExceptionResolver.resolveException(
				request, response, null, new RateLimitExceededException(decision.retryAfter()));
	}
}
