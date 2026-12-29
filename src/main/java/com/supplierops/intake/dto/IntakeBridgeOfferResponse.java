package com.supplierops.intake.dto;

import java.util.UUID;

/**
 * Esito del ponte quando il workflow ha creato (o già creato) la bozza di offerta.
 *
 * <p>Ha la stessa forma del risultato di {@code POST /api/v1/intake/offers}: l'interfaccia può
 * mostrare subito offerta, stato, provenienza, richiesta, fornitore e numero di righe, con il
 * collegamento alla bozza. {@code null} significa che il dato non è arrivato dal workflow.</p>
 *
 * @param offerId identificativo della bozza di offerta
 * @param status stato dell'offerta (per una bozza nuova: {@code DRAFT})
 * @param source provenienza dell'offerta ({@code INTAKE})
 * @param rfqNumber numero leggibile della richiesta di offerta
 * @param supplierVatNumber partita IVA del fornitore dell'offerta
 * @param lineCount numero di righe registrate nella bozza
 */
public record IntakeBridgeOfferResponse(UUID offerId, String status, String source, String rfqNumber,
                                        String supplierVatNumber, Integer lineCount) {
}
