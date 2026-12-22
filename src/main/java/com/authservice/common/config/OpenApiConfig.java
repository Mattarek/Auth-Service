package com.authservice.common.config;

import com.authservice.common.error.ErrorCode;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;

@Configuration
public class OpenApiConfig {
	public static final String BEARER_AUTH = "bearerAuth";
	private static final String PROBLEM_DETAIL_SCHEMA = "ProblemDetail";

	private static Schema<?> problemDetailSchema() {
		final Schema<?> fieldViolation = new ObjectSchema()
				.addProperty("field", new StringSchema().example("email"))
				.addProperty("message", new StringSchema().example("must be a well-formed email address"));

		return new ObjectSchema()
				.description("RFC 9457 problem detail returned for every error")
				.addProperty("type", new StringSchema().example("about:blank"))
				.addProperty("title", new StringSchema().example("Validation failed"))
				.addProperty("status", new IntegerSchema().example(400))
				.addProperty("detail", new StringSchema().example("Request contains invalid fields"))
				.addProperty("instance", new StringSchema().example("/api/v1/accounts"))
				.addProperty("code", new StringSchema()._enum(Arrays.stream(ErrorCode.values()).map(Enum::name).toList()))
				.addProperty("errors", new ArraySchema().items(fieldViolation)
						.description("Present only for VALIDATION_FAILED"));
	}

	private static Content problemDetailContent() {
		return new Content().addMediaType(
				org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE,
				new MediaType().schema(new Schema<>().$ref(PROBLEM_DETAIL_SCHEMA)));
	}

	private static boolean isError(final String responseCode) {
		return responseCode.startsWith("4") || responseCode.startsWith("5");
	}

	@Bean
	OpenAPI authServiceOpenApi() {
		return new OpenAPI()
				.info(new Info()
						.title("Auth Service API")
						.version("v1")
						.description("Account registration, login with JWT access tokens and password management."))
				.components(new Components()
						.addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
								.type(SecurityScheme.Type.HTTP)
								.scheme("bearer")
								.bearerFormat("JWT")));
	}

	// every 4xx/5xx declared on a controller gets the same ProblemDetail body, so controllers list only codes;
	// the schema is registered here, because springdoc drops unreferenced schemas before customizers run
	@Bean
	OpenApiCustomizer problemDetailErrorResponses() {
		return openApi -> {
			openApi.getComponents().addSchemas(PROBLEM_DETAIL_SCHEMA, problemDetailSchema());
			openApi.getPaths().values().forEach(pathItem ->
					pathItem.readOperations().forEach(operation ->
							operation.getResponses().forEach((responseCode, response) -> {
								if (isError(responseCode)) {
									response.setContent(problemDetailContent());
								}
							})));
		};
	}
}
