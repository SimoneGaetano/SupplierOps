package com.supplierops.common.error;

import java.util.List;

import org.springframework.http.HttpStatus;

/**
 * Dati di intake incoerenti con il dominio: {@code 422} con l'elenco completo dei problemi.
 *
 * <p>È l'esito che distingue il contratto di intake dagli altri: il chiamante non riceve il primo
 * errore incontrato ma <strong>tutti</strong> i problemi rilevati, uno per voce in {@code errors[]},
 * e nessuna scrittura viene effettuata. Una risposta parziale obbligherebbe l'operatore a
 * correggere un campo per volta, cioè a rifare l'estrazione per ogni errore.</p>
 *
 * <p>Il corpo della richiesta è sintatticamente valido: quello che non torna è il contenuto
 * rispetto all'archivio (richiesta inesistente o non inviata, fornitore non invitato, SKU
 * sconosciuto, copertura incompleta, prezzi non validi, campo obbligatorio mancante).</p>
 */
public class IntakeValidationException extends ApiException {

    public IntakeValidationException(List<ApiFieldError> errors) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, ApiErrorCode.INTAKE_VALIDATION_FAILED,
                "Dati di intake non validi: " + errors.size()
                        + (errors.size() == 1 ? " problema rilevato" : " problemi rilevati"),
                errors);
    }
}
