package com.supplierops.incident.dto;

import jakarta.validation.constraints.Size;

/**
 * Chiusura di una contestazione, in un senso o nell'altro.
 *
 * <p>La <strong>presenza</strong> della nota è validata nel service e non con un'annotazione: ha un
 * codice di errore proprio ({@code resolution_note_required}) e una stringa di soli spazi deve
 * valere come assente, cosa che un vincolo sintattico non esprime da solo. La lunghezza invece è un
 * vincolo di formato e resta un'annotazione, così un testo troppo lungo produce un 400 sul campo e
 * non un errore di integrità dal database.</p>
 *
 * @param note spiegazione della chiusura, obbligatoria
 */
public record IncidentResolutionRequest(
        @Size(max = 1000, message = "La nota non può superare 1000 caratteri")
        String note) {
}
