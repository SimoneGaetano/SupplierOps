package com.supplierops.user.dto;

/**
 * Coppia di token restituita da login e refresh.
 *
 * <p>{@code tokenType} è sempre {@code Bearer}; le durate sono in secondi, come nel campo
 * {@code expires_in} della RFC 6749. In caso di rotazione {@code refreshTokenExpiresIn} indica il
 * tempo residuo della famiglia: la scadenza assoluta non viene prorogata.</p>
 *
 * @param accessToken JWT HS256 da usare come {@code Authorization: Bearer}
 * @param tokenType tipo di token, sempre {@code Bearer}
 * @param expiresIn durata residua dell'access token in secondi
 * @param refreshToken nuovo refresh token opaco
 * @param refreshTokenExpiresIn durata residua della famiglia di refresh token in secondi
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn,
                            String refreshToken, long refreshTokenExpiresIn) {
}
