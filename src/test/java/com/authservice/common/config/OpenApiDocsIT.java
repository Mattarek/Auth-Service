package com.authservice.common.config;

import com.authservice.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"springdoc.api-docs.enabled=true", "springdoc.swagger-ui.enabled=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class OpenApiDocsIT {
	private static final String API_DOCS_URL = "/v3/api-docs";
	private static final String LOGIN = "$.paths['/api/v1/auth/login'].post";
	private static final String CHANGE_PASSWORD = "$.paths['/api/v1/accounts/me/password'].put";

	@Autowired
	private MockMvc mockMvc;

	@Test
	void shouldRequireBearerTokenOnlyForProtectedOperations_whenApiDocsAreRequested() throws Exception {
		// when
		final ResultActions result = mockMvc.perform(get(API_DOCS_URL));

		// then
		result.andExpect(status().isOk())
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
				.andExpect(jsonPath(CHANGE_PASSWORD + ".security[0].bearerAuth").isArray())
				.andExpect(jsonPath(LOGIN + ".security").doesNotExist());
	}

	@Test
	void shouldDescribeErrorsAsProblemDetail_whenOperationDeclaresErrorResponses() throws Exception {
		// when
		final ResultActions result = mockMvc.perform(get(API_DOCS_URL));

		// then
		result.andExpect(status().isOk())
				.andExpect(jsonPath(LOGIN + ".responses['200'].content['application/json'].schema['$ref']")
						.value("#/components/schemas/LoginResponse"))
				.andExpect(jsonPath(LOGIN + ".responses['401'].content['application/problem+json'].schema['$ref']")
						.value("#/components/schemas/ProblemDetail"))
				.andExpect(jsonPath(LOGIN + ".responses['429'].description").isNotEmpty())
				.andExpect(jsonPath("$.components.schemas.ProblemDetail.properties.code.enum")
						.value(org.hamcrest.Matchers.hasItem("RATE_LIMIT_EXCEEDED")));
	}

	@Test
	void shouldServeSwaggerUi_whenDocumentationIsEnabled() throws Exception {
		// when
		final ResultActions result = mockMvc.perform(get("/swagger-ui/index.html"));

		// then
		result.andExpect(status().isOk());
	}
}
