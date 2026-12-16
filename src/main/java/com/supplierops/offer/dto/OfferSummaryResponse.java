package com.supplierops.offer.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import com.supplierops.offer.domain.OfferSource;
import com.supplierops.offer.domain.OfferStatus;

/**
 * Offerta in forma leggera: chi ha risposto, con quale stato, quanto vale e fino a quando.
 *
 * <p>È la rappresentazione dell'elenco delle offerte di una richiesta e della risposta alla
 * selezione. Le righe non ci sono: chi le vuole chiede il dettaglio. {@code expired} è calcolato in
 * lettura con l'orologio dell'applicazione, perché la scadenza non è uno stato memorizzato.</p>
 *
 * <p>{@code source} dice se la bozza è nata a mano o da un documento: nell'elenco il buyer vede
 * subito quali offerte aspettano una sua verifica prima della presentazione.</p>
 */
public record OfferSummaryResponse(UUID id, UUID rfqId, UUID supplierId, String supplierName,
                                   OfferStatus status, BigDecimal total, String currency,
                                   LocalDate validUntil, boolean expired, OfferSource source,
                                   Instant submittedAt, Instant selectedAt, Instant rejectedAt,
                                   Instant withdrawnAt) {
}
