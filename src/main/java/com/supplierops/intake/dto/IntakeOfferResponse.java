package com.supplierops.intake.dto;

import java.util.UUID;

import com.supplierops.offer.domain.OfferSource;
import com.supplierops.offer.domain.OfferStatus;

/**
 * Esito di una chiamata di intake: l'offerta creata (o già esistente, in caso di ripetizione).
 *
 * <p>Il corpo è volutamente breve: chi ha inviato il documento deve poter ritrovare l'offerta e
 * capire che è una bozza da verificare. {@code status} e {@code source} dicono esattamente questo:
 * la bozza esiste, è arrivata da un documento e nessuno l'ha presentata. {@code lineCount} evita
 * una seconda chiamata per controllare che tutte le righe siano state registrate.</p>
 *
 * @param offerId identificativo dell'offerta creata
 * @param status stato dell'offerta: {@code DRAFT} alla creazione
 * @param source provenienza: {@code INTAKE}
 * @param rfqNumber numero della richiesta di offerta
 * @param supplierVatNumber partita IVA del fornitore, normalizzata
 * @param lineCount numero di righe registrate
 */
public record IntakeOfferResponse(UUID offerId, OfferStatus status, OfferSource source,
                                  String rfqNumber, String supplierVatNumber, int lineCount) {
}
