package com.supplierops.user.dto;

import java.util.Set;

import com.supplierops.user.domain.UserRole;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/**
 * Modifica di ruoli e stato di attività di un utente.
 *
 * <p>PATCH parziale: entrambi i campi sono opzionali, ma almeno uno deve essere presente.
 * {@code roles} sostituisce l'intero insieme (non aggiunge), {@code active=false} disattiva
 * l'utente e revoca le sue sessioni. Il body non può contenere la password: il reset da admin è
 * fuori scope in M2.</p>
 */
public record UpdateUserRequest(
        Set<@NotNull(message = "Il ruolo non può essere nullo") UserRole> roles,
        Boolean active) {

    @AssertTrue(message = "Specificare almeno uno tra roles e active")
    public boolean isAtLeastOneFieldPresent() {
        return roles != null || active != null;
    }
}
