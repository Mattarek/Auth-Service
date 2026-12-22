package com.authservice.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
		@Schema(example = "jan.kowalski@example.com")
		@NotBlank @Email String email,
		@Schema(example = "correcthorse1")
		@NotBlank String password
) {
	@Override
	public String toString() {
		return "LoginRequest[email=" + email + ", password=***]";
	}
}
