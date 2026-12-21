package com.authservice.token;

public enum TokenPurpose {
	ACTIVATION(true),
	PASSWORD_RESET(true),
	PASSWORD_EXPIRY(false);
	// true: issuing a new token deletes the unused ones, only the latest link works
	private final boolean singleActive;

	TokenPurpose(final boolean singleActive) {
		this.singleActive = singleActive;
	}

	public boolean isSingleActive() {
		return singleActive;
	}
}
