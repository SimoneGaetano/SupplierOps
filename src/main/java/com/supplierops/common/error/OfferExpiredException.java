package com.supplierops.common.error;

import java.time.LocalDate;

import org.springframework.http.HttpStatus;

/**
 * Offerta scaduta: la data di validità dichiarata dal fornitore è passata.
 *
 * <p>Un'offerta scaduta resta leggibile e resta nel confronto, ma non si presenta e non si
 * seleziona: aggiudicarla significherebbe comprare a condizioni che il fornitore ha già ritirato.</p>
 */
public class OfferExpiredException extends ApiException {

    public OfferExpiredException(String supplierName, LocalDate validUntil) {
        super(HttpStatus.CONFLICT, ApiErrorCode.OFFER_EXPIRED,
                "L'offerta del fornitore " + supplierName + " è scaduta il " + validUntil);
    }
}
