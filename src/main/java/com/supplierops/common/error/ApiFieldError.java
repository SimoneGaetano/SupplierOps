package com.supplierops.common.error;

/**
 * Voce dell'array {@code errors[]} di un {@code ProblemDetail}: campo e messaggio.
 *
 * @param field nome del campo (o del parametro) che ha fallito la validazione
 * @param message messaggio leggibile, senza dettagli interni
 */
public record ApiFieldError(String field, String message) {
}
