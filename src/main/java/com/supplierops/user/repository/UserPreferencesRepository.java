package com.supplierops.user.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.supplierops.user.domain.UserPreferences;

/**
 * Persistenza delle preferenze utente: una riga per utente, cercata per {@code user_id}.
 */
public interface UserPreferencesRepository extends JpaRepository<UserPreferences, UUID> {

    Optional<UserPreferences> findByUserId(UUID userId);
}
