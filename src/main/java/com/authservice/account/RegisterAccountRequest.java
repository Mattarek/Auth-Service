package com.authservice.account;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterAccountRequest(
		@Schema(example = "jan.kowalski@example.com")
		@NotBlank @Email @Size(max = 254) String email,
		@Schema(description = "Checked against the password policy", example = "batterystaple2")
		@NotBlank String password
) {
	@Override
	public String toString() {
		return "RegisterAccountRequest[email=" + email + "]";
	}
}
