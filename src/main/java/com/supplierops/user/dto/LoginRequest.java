package com.supplierops.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Credenziali di login.
 *
 * <p>La password <strong>non</strong> ha regole di lunghezza in ingresso: una password vecchia o
 * sbagliata deve produrre lo stesso 401 di una troppo corta, non un errore di validazione che
 * riveli indirettamente la policy.</p>
 *
 * @param email email dell'utente (confronto case-insensitive)
 * @param password password in chiaro, solo in transito TLS e mai loggata
 */
public record LoginRequest(
        @NotBlank(message = "L'email è obbligatoria")
        @Email(message = "L'email non è valida")
        @Size(max = 320, message = "L'email non può superare 320 caratteri")
        String email,

        @NotBlank(message = "La password è obbligatoria")
        String password) {
}
