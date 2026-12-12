package com.supplierops.report.repository;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Riga aggregata dei KPI di un fornitore, letta da una sola query.
 *
 * <p>È una <strong>projection</strong> e non un DTO dell'API: contiene anche i conteggi intermedi
 * (righe, quantità, somme) che servono a calcolare i valori, e non viene mai serializzata. I nomi
 * dei metodi coincidono con gli alias della query nativa, scritti fra virgolette perché PostgreSQL
 * altrimenti li porterebbe in minuscolo.</p>
 */
public interface SupplierMetricsProjection {

    UUID getSupplierId();

    String getSupplierName();

    /** Ordini approvati nella finestra: insieme B, denominatore del tasso di incidenti. */
    long getApprovedOrders();

    /** Ordini completi: insieme C, denominatore dell'on-time. */
    long getCompletedOrders();

    /** Ordini con almeno una consegna: insieme D, denominatore di fill rate e lead time. */
    long getDeliveredOrders();

    /** Righe degli ordini di D: sono quelle sommate dal fill rate. */
    long getDeliveredOrderLines();

    BigDecimal getQuantityOrdered();

    BigDecimal getQuantityReceived();

    /** Somma dei giorni fra approvazione e prima consegna sugli ordini di D. */
    long getLeadTimeDaysSum();

    /** Ordini completati entro la data promessa: numeratore dell'on-time. */
    long getOnTimeOrders();

    /** Incidenti degli ordini di B: numeratore del tasso di incidenti. */
    long getIncidentCount();

    long getOpenIncidentCount();
}
