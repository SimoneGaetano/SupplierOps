package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * Il provider del modello non è raggiungibile o ha risposto in modo inatteso: {@code 503}.
 *
 * <p>È un problema del servizio esterno, non della domanda: la domanda potrebbe essere corretta e
 * si può ripetere quando il provider torna disponibile. Il messaggio non contiene né l'indirizzo
 * del provider né la chiave: quelli restano nella configurazione del server.</p>
 */
public class AssistantUnavailableException extends ApiException {

    public AssistantUnavailableException(String detail) {
        super(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.ASSISTANT_UNAVAILABLE, detail);
    }
}
