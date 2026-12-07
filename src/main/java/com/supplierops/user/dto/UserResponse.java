package com.supplierops.user.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.supplierops.user.domain.UserRole;

/**
 * Rappresentazione pubblica di un utente.
 *
 * <p>Non contiene mai {@code passwordHash} né hash di token: il DTO è il confine del modulo
 * {@code user} verso l'esterno e le entity JPA non vengono esposte. I ruoli sono ordinati per nome
 * per rendere deterministico il JSON (utile nei test e nei confronti).</p>
 */
public record UserResponse(UUID id, String email, String fullName, boolean active,
                           List<UserRole> roles, Instant createdAt) {
}
