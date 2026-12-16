package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * La chiave di idempotenza dell'intake è già stata usata per un'offerta, ma il corpo della nuova
 * richiesta non corrisponde a quella offerta: {@code 409}.
 *
 * <p>La chiave identifica il documento elaborato. Ripetere la stessa chiamata è ammesso e produce
 * {@code 200} con la stessa offerta; riusare la chiave con un contenuto diverso no, perché
 * significherebbe o perdere il secondo documento o sovrascrivere il primo. Nessuna modifica viene
 * applicata: il chiamante deve usare una chiave nuova, cioè il documento nuovo.</p>
 */
public class IdempotencyKeyReusedException extends ApiException {

    public IdempotencyKeyReusedException() {
        super(HttpStatus.CONFLICT, ApiErrorCode.IDEMPOTENCY_KEY_REUSED,
                "Chiave di idempotenza già usata con un corpo diverso");
    }
}
