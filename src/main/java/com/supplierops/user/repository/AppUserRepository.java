package com.supplierops.user.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.supplierops.user.domain.AppUser;

/**
 * Accesso agli utenti. La ricerca per email è {@code IgnoreCase} perché il database garantisce
 * l'unicità su {@code lower(email)}: l'applicazione non deve fidarsi del caso digitato dal client.
 */
public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);
}
