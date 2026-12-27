package com.supplierops.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Modifica del profilo dell'utente autenticato: solo il nome completo.
 *
 * <p>Email, ruoli e stato di attivazione non sono modificabili dall'utente: restano di competenza
 * dell'amministratore o del bootstrap. Il nome viene ripulito dagli spazi esterni nel service e la
 * lunghezza massima (150) è quella della colonna {@code app_user.full_name}.</p>
 */
public record UpdateProfileRequest(
        @NotBlank(message = "Il nome è obbligatorio")
        @Size(min = 1, max = 150, message = "Il nome deve contenere da 1 a 150 caratteri")
        String fullName
) {
}
