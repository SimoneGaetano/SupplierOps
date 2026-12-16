/**
 * Modulo intake: riceve i dati <strong>estratti</strong> da un documento commerciale e crea una
 * bozza di offerta per un fornitore invitato.
 *
 * <p>L'intake non è un secondo percorso di creazione: valida ciò che il documento dichiara contro
 * l'archivio e poi chiama il caso d'uso del modulo offerte, che applica le regole di sempre. Qui
 * vivono tre cose che il core non ha: una credenziale dedicata alla pipeline (chiave API, non un
 * utente), un contratto stretto che risponde con <em>tutti</em> i problemi insieme, e la
 * provenienza dell'offerta ({@code source = INTAKE} con la chiave di idempotenza del documento).</p>
 *
 * <p>Il modulo non conosce n8n, non conosce il modello che ha letto il documento e non contiene
 * chiamate a servizi esterni: quello che riceve è un dato non attendibile, esattamente come il
 * corpo di qualunque altra richiesta.</p>
 *
 * <p>L'offerta nasce sempre {@code DRAFT}: nessuna automazione presenta, seleziona o conferma. Il
 * buyer verifica la bozza e la presenta con l'endpoint normale delle offerte.</p>
 */
package com.supplierops.intake;
