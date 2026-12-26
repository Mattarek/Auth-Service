package com.authservice.passwordreset;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record PasswordResetRequest(
		@Schema(example = "jan.kowalski@example.com")
		@NotBlank @Email String email
) {
}
