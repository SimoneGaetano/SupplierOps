package com.supplierops.search.dto;

/** Tipo del documento restituito da una sezione della ricerca globale. */
public enum SearchKind {

    /** Fornitore dell'anagrafica condivisa. */
    SUPPLIER,

    /** Articolo del catalogo condiviso. */
    PRODUCT,

    /** Richiesta di offerta. */
    RFQ,

    /** Ordine d'acquisto. */
    ORDER,

    /** Contestazione di un ordine. */
    INCIDENT
}
