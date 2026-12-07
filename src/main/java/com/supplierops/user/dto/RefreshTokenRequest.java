package com.supplierops.user.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Richiesta di refresh o logout: contiene il refresh token opaco ricevuto al login.
 *
 * @param refreshToken valore opaco (256 bit Base64URL), mai persistito in chiaro
 */
public record RefreshTokenRequest(
        @NotBlank(message = "Il refresh token è obbligatorio")
        String refreshToken) {
}
