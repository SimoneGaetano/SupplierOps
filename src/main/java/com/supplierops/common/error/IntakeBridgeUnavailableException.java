package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Il servizio n8n del ponte non è raggiungibile o ha risposto in modo inatteso: {@code 503}.
 *
 * <p>È un problema del servizio esterno, non della richiesta: il documento potrebbe essere
 * corretto e l'operazione si può ripetere quando n8n torna disponibile. Il messaggio dice cosa
 * controllare senza esporre l'indirizzo interno configurato.</p>
 */
public class IntakeBridgeUnavailableException extends ApiException {

    public IntakeBridgeUnavailableException(String detail) {
        super(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.INTAKE_BRIDGE_UNAVAILABLE, detail);
    }
}
