package com.supplierops.user.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Sessione attiva dell'utente autenticato, esposta nell'elenco delle sessioni.
 *
 * <p>Non espone mai il refresh token né il suo hash: solo metadati. {@code id} è
 * l'identificativo della sessione (la famiglia di refresh token, stabile attraverso le
 * rotazioni), {@code userAgent} è l'etichetta del browser/dispositivo che l'ha aperta, e
 * {@code current} dice se è la sessione da cui arriva la richiesta.</p>
 */
public record SessionResponse(
        UUID id,
        String userAgent,
        Instant createdAt,
        Instant lastUsedAt,
        Instant expiresAt,
        boolean current
) {
}
