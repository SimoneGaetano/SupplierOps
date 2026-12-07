package com.supplierops.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cambio della propria password.
 *
 * <p>Richiede la password attuale: senza di essa un access token rubato basterebbe a cambiare la
 * password e a prendere il controllo dell'account. La nuova password deve rispettare la policy
 * (almeno 12 caratteri).</p>
 *
 * @param currentPassword password attuale in chiaro, verificata con BCrypt
 * @param newPassword nuova password in chiaro, sottoposta alla policy
 */
public record ChangePasswordRequest(
        @NotBlank(message = "La password attuale è obbligatoria")
        String currentPassword,

        @NotBlank(message = "La nuova password è obbligatoria")
        @Size(min = 12, max = 128, message = "La password deve contenere tra 12 e 128 caratteri")
        String newPassword) {
}
