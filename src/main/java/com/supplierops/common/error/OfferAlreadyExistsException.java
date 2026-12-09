package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Il fornitore ha già risposto a questa richiesta di offerta.
 *
 * <p>La coppia (richiesta, fornitore) è unica: una seconda offerta confonderebbe il confronto e
 * renderebbe ambiguo quale delle due è la risposta del fornitore. Il vincolo unico del database è
 * l'ultima difesa, il service intercetta il caso prima dell'inserimento.</p>
 */
public class OfferAlreadyExistsException extends ApiException {

    public OfferAlreadyExistsException(String supplierName, String rfqNumber) {
        super(HttpStatus.CONFLICT, ApiErrorCode.OFFER_ALREADY_EXISTS,
                "Il fornitore " + supplierName + " ha già un'offerta per la richiesta " + rfqNumber);
    }
}
