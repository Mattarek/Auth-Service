package com.authservice.token;

import com.authservice.account.Account;
import com.authservice.common.error.BusinessException;
import com.authservice.common.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class OneTimeTokenService {
	private final OneTimeTokenRepository oneTimeTokenRepository;
	private final TokenGenerator tokenGenerator;

	@Transactional(propagation = Propagation.MANDATORY)
	public void revokeUnused(final Account account, final TokenPurpose tokenPurpose) {
		oneTimeTokenRepository.deleteUnused(account, tokenPurpose);
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public String issue(
			final Account account,
			final TokenPurpose tokenPurpose,
			final Duration validity,
			final Instant now
	) {
		if (tokenPurpose.isSingleActive()) {
			oneTimeTokenRepository.deleteUnused(account, tokenPurpose);
		}

		final GeneratedToken token = tokenGenerator.generate();

		oneTimeTokenRepository.save(OneTimeToken.issue(account, tokenPurpose, token.hash(), now, validity));
		return token.rawValue();
	}

	@Transactional
	public int purgeExpiredBefore(final Instant cutoff) {
		return oneTimeTokenRepository.deleteExpiredBefore(cutoff);
	}

	@Transactional(propagation = Propagation.MANDATORY)
	public OneTimeToken consume(
			final String rawToken,
			final TokenPurpose tokenPurpose,
			final Instant now
	) {
		final OneTimeToken token = oneTimeTokenRepository
				.findByTokenHashAndPurpose(tokenGenerator.hash(rawToken), tokenPurpose)
				.filter(found -> !found.isUsed())
				.orElseThrow(() -> new BusinessException(ErrorCode.TOKEN_INVALID));

		if (token.isExpiredAt(now)) {
			throw new BusinessException(ErrorCode.TOKEN_EXPIRED);
		}
		token.markUsed(now);
		return token;
	}
}
