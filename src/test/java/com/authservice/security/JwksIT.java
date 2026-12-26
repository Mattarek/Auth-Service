package com.authservice.security;

import com.authservice.TestcontainersConfiguration;
import com.authservice.account.Role;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class JwksIT {
	private static final String JWKS_URL = "/.well-known/jwks.json";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private AccessTokenIssuer accessTokenIssuer;

	@Test
	void shouldPublishOnlyPublicSigningKey_whenJwksIsRequested() throws Exception {
		// when
		final ResultActions result = mockMvc.perform(get(JWKS_URL));
		// then
		result.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=900, public"))
				.andExpect(jsonPath("$.keys.length()").value(1))
				.andExpect(jsonPath("$.keys[0].kty").value("RSA"))
				.andExpect(jsonPath("$.keys[0].use").value("sig"))
				.andExpect(jsonPath("$.keys[0].alg").value("RS256"))
				.andExpect(jsonPath("$.keys[0].kid").isNotEmpty())
				.andExpect(jsonPath("$.keys[0].n").isNotEmpty())
				.andExpect(jsonPath("$.keys[0].e").isNotEmpty())
				.andExpect(jsonPath("$.keys[0].d").doesNotExist());
	}

	@Test
	void shouldVerifyIssuedAccessToken_whenOnlyPublishedKeyIsUsed() throws Exception {
		// given
		final AccessToken accessToken = accessTokenIssuer.issue(UUID.randomUUID(), Role.USER, Instant.now());
		final String jwksJson = mockMvc.perform(get(JWKS_URL))
				.andReturn().getResponse().getContentAsString();
		final RSAKey publishedKey = JWKSet.parse(jwksJson).getKeys().getFirst().toRSAKey();
		final JwtDecoder externalDecoder = NimbusJwtDecoder.withPublicKey(publishedKey.toRSAPublicKey()).build();
		// when
		final Jwt jwt = externalDecoder.decode(accessToken.value());
		// then
		assertThat(jwt.getHeaders()).containsEntry("kid", publishedKey.getKeyID());
	}
}
