package com.supplierops.order.dto;

import jakarta.validation.constraints.Size;

/**
 * Rifiuto di un ordine in attesa di approvazione.
 *
 * <p>La <strong>presenza</strong> della motivazione è validata nel service e non con un'annotazione di
 * Bean Validation: il caso ha un codice di errore proprio ({@code rejection_reason_required}) e la
 * stringa vuota o di soli spazi deve valere come assente, cosa che un vincolo sintattico non
 * esprimerebbe da solo. La <strong>lunghezza</strong> invece è un vincolo di formato e resta
 * un'annotazione, così un testo troppo lungo produce un {@code 400} sul campo e non un errore di
 * integrità dal database.</p>
 *
 * @param reason motivazione del rifiuto, non vuota, al massimo 500 caratteri
 */
public record RejectOrderRequest(
        @Size(max = 500, message = "La motivazione non può superare 500 caratteri")
        String reason) {
}
