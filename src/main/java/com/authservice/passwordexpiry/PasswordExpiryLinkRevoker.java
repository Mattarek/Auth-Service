package com.authservice.passwordexpiry;

import com.authservice.account.AccountRepository;
import com.authservice.account.PasswordChangedEvent;
import com.authservice.token.OneTimeTokenService;
import com.authservice.token.TokenPurpose;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class PasswordExpiryLinkRevoker {
	private final AccountRepository accountRepository;
	private final OneTimeTokenService oneTimeTokenService;

	// plain @EventListener: runs synchronously inside the transaction that changed the password
	@EventListener
	void onPasswordChanged(final PasswordChangedEvent event) {
		oneTimeTokenService.revokeUnused(
				accountRepository.getReferenceById(event.accountId()), TokenPurpose.PASSWORD_EXPIRY);
	}
}