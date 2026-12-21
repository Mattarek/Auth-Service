package com.authservice.account;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {
	boolean existsByEmail(String email);

	Optional<Account> findByEmail(String email);

	@Query("SELECT a.passwordChangedAt FROM Account a WHERE a.id = :id")
	Optional<Instant> findPasswordChangedAtById(UUID id);

	List<Account> findAllByStatusAndPasswordChangedAtBetween(AccountStatus status, Instant from, Instant to);
}
