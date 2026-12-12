/**
 * Modulo indicatori e report: metriche di performance dei fornitori, in sola lettura.
 *
 * <p>Quattro indicatori per fornitore — puntualità, fill rate, lead time medio e tasso di incidenti
 * — calcolati a richiesta su una finestra di date, con numeratore e denominatore esposti. Le
 * definizioni vivono in un solo posto, il dominio del progetto; qui c'è solo il calcolo. Il modulo
 * non scrive nulla e non espone alcuna operazione di modifica.</p>
 */
package com.supplierops.report;
