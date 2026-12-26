package com.authservice.account;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ChangePasswordRequest(
		@Schema(example = "correcthorse1")
		@NotBlank String currentPassword,
		@Schema(description = "Checked against the password policy", example = "batterystaple2")
		@NotBlank String newPassword
) {
	@Override
	public String toString() {
		return "ChangePasswordRequest[currentPassword=***, newPassword=***]";
	}
}
