package com.authservice.account;

import java.util.UUID;

public record PasswordChangedEvent(UUID accountId, String email) {
}
