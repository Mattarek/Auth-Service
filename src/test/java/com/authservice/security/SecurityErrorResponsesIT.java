package com.authservice.security;

import com.authservice.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class SecurityErrorResponsesIT {
	private static final String CHANGE_PASSWORD_URL = "/api/v1/accounts/me/password";

	@Autowired
	private MockMvc mockMvc;

	@Test
	void shouldReturnProblemDetail_whenProtectedEndpointIsCalledWithoutToken() throws Exception {
		// when
		final ResultActions result = mockMvc.perform(put(CHANGE_PASSWORD_URL));

		// then
		result.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void shouldReturnProblemDetail_whenTokenIsInvalid() throws Exception {
		// when
		final ResultActions result = mockMvc.perform(put(CHANGE_PASSWORD_URL)
				.header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token"));

		// then
		result.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}

	@Test
	void shouldRequireAuthentication_whenEndpointIsNotPublic() throws Exception {
		// when
		final ResultActions result = mockMvc.perform(get("/api/v1/accounts"));

		// then
		result.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
	}
}
