/**
 * Modulo incidenti di procurement (M7): ritardi, quantità mancanti, merce errata o danneggiata.
 *
 * <p>Ogni incidente è collegato a un ordine e, quando pertinente, a una consegna o riga di consegna.
 * La contestazione non modifica quantità né stato di adempimento: si apre con tipo e descrizione e
 * si chiude con una nota.</p>
 */
package com.supplierops.incident;
