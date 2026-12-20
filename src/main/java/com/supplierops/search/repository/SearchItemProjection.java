package com.supplierops.search.repository;

import java.util.UUID;

/**
 * Riga di risultato letta dalla query di una sezione, nella forma comune a tutte.
 *
 * <p>È una <strong>projection</strong> e non un DTO dell'API: contiene esattamente i quattro
 * valori che la query calcola (identificativo, etichetta, dettaglio, stato) e il tipo del
 * documento lo aggiunge il service, che sa da quale sezione arriva la riga. I nomi dei metodi
 * coincidono con gli alias della query nativa, scritti fra virgolette perché PostgreSQL
 * altrimenti li porterebbe in minuscolo.</p>
 */
public interface SearchItemProjection {

    /** Identificativo del documento da aprire nel dettaglio. */
    UUID getId();

    /** Testo principale: nome, numero del documento o descrizione dell'incidente. */
    String getLabel();

    /** Testo secondario: l'altro campo cercato o il contesto utile alla barra di ricerca. */
    String getDetail();

    /** Stato leggibile del documento; per le anagrafiche {@code ACTIVE} o {@code INACTIVE}. */
    String getStatus();
}
