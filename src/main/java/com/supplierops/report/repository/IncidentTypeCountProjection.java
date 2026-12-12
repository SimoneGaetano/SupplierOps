package com.supplierops.report.repository;

/**
 * Numero di incidenti di un tipo fra gli ordini approvati del fornitore nella finestra.
 *
 * <p>Il tipo arriva come stringa e viene convertito nel service: la conversione esplicita evita di
 * dipendere dal comportamento della projection sulle colonne testuali.</p>
 */
public interface IncidentTypeCountProjection {

    String getIncidentType();

    long getIncidentCount();
}
