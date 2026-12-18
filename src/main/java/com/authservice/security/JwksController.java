package com.authservice.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

@RestController
class JwksController {
	private static final Duration CACHE_DURATION = Duration.ofMinutes(15);
	private final Map<String, Object> publicJwks;

	JwksController(final RSAKey jwtSingingKey) {
		publicJwks = new JWKSet(jwtSingingKey.toPublicJWK()).toJSONObject();
	}

	@GetMapping("/.well-known/jwks.json")
	ResponseEntity<Map<String, Object>> jwks() {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.maxAge(CACHE_DURATION).cachePublic())
				.body(publicJwks);
	}
}
