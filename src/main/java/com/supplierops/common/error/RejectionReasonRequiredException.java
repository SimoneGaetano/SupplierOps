package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Il rifiuto di un ordine è arrivato senza una motivazione utilizzabile.
 *
 * <p>Un rifiuto senza motivo non è verificabile a posteriori: chi ha chiesto l'acquisto non saprebbe
 * cosa correggere. La stringa vuota e quella di soli spazi valgono come assenti.</p>
 */
public class RejectionReasonRequiredException extends ApiException {

    public RejectionReasonRequiredException(String orderNumber) {
        super(HttpStatus.BAD_REQUEST, ApiErrorCode.REJECTION_REASON_REQUIRED,
                "Il rifiuto dell'ordine " + orderNumber + " richiede una motivazione");
    }
}
