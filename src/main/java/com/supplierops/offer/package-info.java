/**
 * Modulo offerte dei fornitori: offerte, righe, confronto e selezione della vincitrice.
 *
 * <p>Un'offerta è la risposta di un fornitore invitato a una richiesta di offerta. Nasce come
 * bozza registrata da chi gestisce il procurement (non esiste un portale fornitori), si compone con
 * prezzo unitario e tempi per ogni riga della richiesta e diventa una dichiarazione alla
 * presentazione. Non memorizza quantità né totali: la quantità è della richiesta, gli importi si
 * calcolano in lettura.</p>
 *
 * <p>La selezione è intera e completa: un'offerta sola per richiesta, tutte le righe coperte, e in
 * un'unica transazione la richiesta diventa {@code AWARDED}, l'offerta {@code SELECTED} e le altre
 * {@code REJECTED}. Il confronto è una matrice ordinata per nome del fornitore, senza classifica.</p>
 */
package com.supplierops.offer;
