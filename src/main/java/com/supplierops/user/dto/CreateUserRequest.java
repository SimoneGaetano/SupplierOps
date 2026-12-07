package com.supplierops.user.dto;

import java.util.Set;

import com.supplierops.user.domain.UserRole;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Creazione di un utente da parte di un ADMIN.
 *
 * <p>La password in ingresso rispetta la stessa policy del cambio password (12 caratteri): la
 * validazione sintattica qui evita di arrivare al service con input palesemente invalido, ma la
 * decisione finale resta del service, che riapplica la policy.</p>
 *
 * @param email email unica (case-insensitive), normalizzata in minuscolo dal service
 * @param fullName nome e cognome visualizzati
 * @param password password iniziale in chiaro
 * @param roles ruoli assegnati; almeno uno
 */
public record CreateUserRequest(
        @NotBlank(message = "L'email è obbligatoria")
        @Email(message = "L'email non è valida")
        @Size(max = 320, message = "L'email non può superare 320 caratteri")
        String email,

        @NotBlank(message = "Il nome è obbligatorio")
        @Size(max = 150, message = "Il nome non può superare 150 caratteri")
        String fullName,

        @NotBlank(message = "La password è obbligatoria")
        @Size(min = 12, max = 128, message = "La password deve contenere tra 12 e 128 caratteri")
        String password,

        @NotEmpty(message = "Assegnare almeno un ruolo")
        Set<@NotNull(message = "Il ruolo non può essere nullo") UserRole> roles) {
}
