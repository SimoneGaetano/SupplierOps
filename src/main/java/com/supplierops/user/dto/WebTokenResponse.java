package com.supplierops.user.dto;

/**
 * Coppia di token per il browser: access token nel corpo, refresh token nel cookie.
 *
 * <p>È la risposta degli endpoint web di sessione. A differenza di {@link TokenResponse} non ha
 * il campo {@code refreshToken}: il refresh viaggia solo nel cookie {@code HttpOnly}, che il
 * JavaScript della pagina non può leggere. Il client tiene l'access token in memoria e lo invia
 * come {@code Authorization: Bearer} alle API.</p>
 *
 * @param accessToken JWT HS256 da usare come {@code Authorization: Bearer}
 * @param tokenType tipo di token, sempre {@code Bearer}
 * @param expiresIn durata residua dell'access token in secondi
 */
public record WebTokenResponse(String accessToken, String tokenType, long expiresIn) {
}
