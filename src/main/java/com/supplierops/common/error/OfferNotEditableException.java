package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Modifica richiesta su un'offerta che non è più una bozza.
 *
 * <p>Righe, nota e validità si cambiano finché l'offerta non è presentata. Dopo, il fornitore ha
 * dichiarato qualcosa: la strada è il ritiro, non la correzione silenziosa.</p>
 */
public class OfferNotEditableException extends ApiException {

    public OfferNotEditableException(String supplierName, Enum<?> status) {
        super(HttpStatus.CONFLICT, ApiErrorCode.OFFER_NOT_EDITABLE,
                "L'offerta del fornitore " + supplierName + " non è modificabile nello stato " + status);
    }
}
