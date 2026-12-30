package com.supplierops.assistant.service;

import java.util.UUID;

/**
 * Un documento che gli strumenti hanno davvero letto in questo turno: record, etichetta e rotta.
 *
 * <p>Nasce solo dentro {@link AssistantToolContext#cite}: non esiste un percorso in cui il modello
 * possa creare una citazione, perché il testo che produce non viene mai interpretato come elenco di
 * documenti. È l'unica fonte di {@code citations[]} nella risposta.</p>
 *
 * @param id identificativo del record letto
 * @param type tipo del documento ({@code ORDER}, {@code RFQ}, {@code OFFER}, {@code SUPPLIER},
 *     {@code PRODUCT}, {@code DELIVERY}, {@code INCIDENT}, {@code REPORT})
 * @param label etichetta leggibile del record
 * @param href rotta dell'interfaccia che apre il dettaglio
 */
public record AssistantCitation(UUID id, String type, String label, String href) {
}
