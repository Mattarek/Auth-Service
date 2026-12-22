package com.authservice.account;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record AccountResponse(
		@Schema(example = "0193e9a2-7c4b-7d1e-9f3a-2b6c8d0e1f45") UUID id,
		@Schema(example = "jan.kowalski@example.com") String email,
		@Schema(example = "PENDING_ACTIVATION") AccountStatus status
) {
	static AccountResponse from(final Account account) {
		return new AccountResponse(account.getId(), account.getEmail(), account.getStatus());
	}
}
