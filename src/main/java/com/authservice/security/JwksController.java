package com.authservice.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

@Tag(name = "JWKS", description = "Public keys for verifying access tokens")
@RestController
class JwksController {
	private static final Duration CACHE_DURATION = Duration.ofMinutes(15);
	private final Map<String, Object> publicJwks;

	JwksController(final RSAKey jwtSingingKey) {
		publicJwks = new JWKSet(jwtSingingKey.toPublicJWK()).toJSONObject();
	}

	@Operation(
			summary = "Get the public signing keys",
			description = "JSON Web Key Set used by resource servers to verify access token signatures. "
					+ "Contains only public key parameters. Cacheable for 15 minutes."
	)
	@ApiResponse(responseCode = "200", description = "Current key set")
	@GetMapping("/.well-known/jwks.json")
	ResponseEntity<Map<String, Object>> jwks() {
		return ResponseEntity.ok()
				.cacheControl(CacheControl.maxAge(CACHE_DURATION).cachePublic())
				.body(publicJwks);
	}
}
