/**
 * Modulo ricerca globale: una sola barra di ricerca per fornitori, prodotti, richieste di offerta,
 * ordini e incidenti.
 *
 * <p>Il modulo è in <strong>sola lettura</strong> e non introduce permessi nuovi: ogni risultato
 * esiste solo se l'utente potrebbe già aprirlo con l'endpoint di lettura del modulo di
 * appartenenza (ambito "record propri" su richieste, ordini e incidenti; anagrafiche condivise).
 * Le query sono native e leggono più tabelle in sola lettura, come fanno i KPI: è un'eccezione
 * dichiarata al confine fra moduli, perché una ricerca per sezione deve costare una query e non
 * una lettura per riga.</p>
 */
package com.supplierops.search;
