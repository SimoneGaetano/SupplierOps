package com.supplierops.search.service;

import java.util.Arrays;
import java.util.Optional;

/** Le cinque sezioni della ricerca globale, con il nome usato dal parametro {@code types}. */
public enum SearchSection {

    SUPPLIERS("suppliers"),
    PRODUCTS("products"),
    RFQS("rfqs"),
    ORDERS("orders"),
    INCIDENTS("incidents");

    private final String key;

    SearchSection(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }

    /** Sezione il cui nome coincide con il testo, senza distinzione di maiuscole. */
    public static Optional<SearchSection> fromKey(String key) {
        return Arrays.stream(values())
                .filter(section -> section.key.equals(key))
                .findFirst();
    }
}
