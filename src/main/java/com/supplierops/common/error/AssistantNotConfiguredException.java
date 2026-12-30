package com.supplierops.common.error;

import org.springframework.http.HttpStatus;

/**
 * L'assistente in sola lettura non è configurato su questo server: {@code 503}.
 *
 * <p>Come per la chiave dell'endpoint di intake e per il ponte verso n8n, una configurazione
 * mancante non deve diventare un endpoint che accetta chiamate né un errore interno: l'assistente
 * risponde che è spento e l'interfaccia mostra il pannello con la spiegazione, senza inviare
 * domande. Succede quando {@code SUPPLIEROPS_ASSISTANT_MODEL} (o l'indirizzo del provider) non è
 * impostata: nei test e sulla demo pubblica il modello è vuoto.</p>
 */
public class AssistantNotConfiguredException extends ApiException {

    public AssistantNotConfiguredException() {
        super(HttpStatus.SERVICE_UNAVAILABLE, ApiErrorCode.ASSISTANT_NOT_CONFIGURED,
                "Assistente non configurato: nessun modello impostato su questo server");
    }
}
