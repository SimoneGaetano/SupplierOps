package com.supplierops.report.repository;

/**
 * Testo delle query dei KPI.
 *
 * <p>Sono <strong>native query</strong> e non JPQL per una ragione precisa: gli indicatori si
 * calcolano con aggregati condizionali ({@code count(*) filter (where …)}, somme per sottoinsieme,
 * differenze fra date UTC) che JPQL non esprime. Le stesse stringhe sono costanti di compilazione,
 * quindi possono essere usate direttamente nelle annotazioni del repository senza duplicare nulla.</p>
 *
 * <p>La finestra è applicata a {@code purchase_order.approved_at} come intervallo semiaperto
 * ({@code >= :fromInstant and < :toExclusive}): gli estremi di data sono inclusivi per chi chiama,
 * e il confronto resta un range sull'indice invece di una conversione di fuso su ogni riga.</p>
 */
final class ReportQueries {

    private ReportQueries() {
    }

    /** Insieme B e aggregati per ordine: righe, consegne e incidenti, calcolati una volta sola. */
    private static final String ORDER_AGGREGATES = """
            with window_orders as (
                select o.id, o.supplier_id, o.fulfillment_status, o.approved_at
                  from purchase_order o
                 where o.status = 'APPROVED'
                   and o.approved_at >= :fromInstant
                   and o.approved_at < :toExclusive
            ),
            line_totals as (
                select l.purchase_order_id,
                       count(*) as line_count,
                       sum(l.quantity_ordered) as quantity_ordered,
                       sum(l.quantity_received) as quantity_received,
                       max(l.lead_time_days_snapshot) as promised_days
                  from purchase_order_line l
                 group by l.purchase_order_id
            ),
            delivery_totals as (
                select d.purchase_order_id,
                       min(d.delivered_at) as first_delivered_at,
                       max(d.delivered_at) as last_delivered_at
                  from delivery d
                 group by d.purchase_order_id
            ),
            incident_totals as (
                select i.purchase_order_id,
                       count(*) as incident_count,
                       count(*) filter (where i.status = 'OPEN') as open_incident_count
                  from incident i
                 group by i.purchase_order_id
            )
            """;

    /**
     * Colonne dei KPI. Le date si leggono in UTC, come le scrive l'applicazione: la data promessa è
     * {@code approved_at + max(lead_time_days_snapshot)} e la consegna di riferimento è l'ultima
     * (a ordine completo non possono esistere consegne successive).
     */
    private static final String METRICS_COLUMNS = """
            select s.id as "supplierId",
                   s.name as "supplierName",
                   count(*) as "approvedOrders",
                   count(*) filter (where w.fulfillment_status = 'RECEIVED') as "completedOrders",
                   count(*) filter (where w.fulfillment_status in ('PARTIALLY_RECEIVED', 'RECEIVED')) as "deliveredOrders",
                   cast(coalesce(sum(lt.line_count) filter (where w.fulfillment_status in ('PARTIALLY_RECEIVED', 'RECEIVED')), 0) as bigint) as "deliveredOrderLines",
                   coalesce(sum(lt.quantity_ordered) filter (where w.fulfillment_status in ('PARTIALLY_RECEIVED', 'RECEIVED')), 0) as "quantityOrdered",
                   coalesce(sum(lt.quantity_received) filter (where w.fulfillment_status in ('PARTIALLY_RECEIVED', 'RECEIVED')), 0) as "quantityReceived",
                   cast(coalesce(sum((dt.first_delivered_at at time zone 'UTC')::date
                                     - (w.approved_at at time zone 'UTC')::date)
                                 filter (where w.fulfillment_status in ('PARTIALLY_RECEIVED', 'RECEIVED')), 0) as bigint) as "leadTimeDaysSum",
                   count(*) filter (where w.fulfillment_status = 'RECEIVED'
                                      and (dt.last_delivered_at at time zone 'UTC')::date
                                          <= (w.approved_at at time zone 'UTC')::date + coalesce(lt.promised_days, 0)) as "onTimeOrders",
                   cast(coalesce(sum(it.incident_count), 0) as bigint) as "incidentCount",
                   cast(coalesce(sum(it.open_incident_count), 0) as bigint) as "openIncidentCount"
              from window_orders w
              join supplier s on s.id = w.supplier_id
              left join line_totals lt on lt.purchase_order_id = w.id
              left join delivery_totals dt on dt.purchase_order_id = w.id
              left join incident_totals it on it.purchase_order_id = w.id
            """;

    private static final String GROUP_BY = " group by s.id, s.name";

    /** Una riga per fornitore con almeno un ordine approvato nella finestra, per nome crescente. */
    static final String SUPPLIER_METRICS_ASCENDING =
            ORDER_AGGREGATES + METRICS_COLUMNS + GROUP_BY + " order by s.name asc";

    /** Lo stesso elenco per nome decrescente: l'unico ordinamento ammesso è il nome del fornitore. */
    static final String SUPPLIER_METRICS_DESCENDING =
            ORDER_AGGREGATES + METRICS_COLUMNS + GROUP_BY + " order by s.name desc";

    /** La stessa aggregazione ristretta a un fornitore: una riga oppure nessuna. */
    static final String SUPPLIER_METRICS_FOR =
            ORDER_AGGREGATES + METRICS_COLUMNS + " where s.id = cast(:supplierId as uuid)" + GROUP_BY;

    /** Conteggio dei fornitori dell'elenco, per la paginazione: una sola query, non una per voce. */
    static final String SUPPLIER_COUNT = """
            select count(distinct o.supplier_id)
              from purchase_order o
             where o.status = 'APPROVED'
               and o.approved_at >= :fromInstant
               and o.approved_at < :toExclusive
            """;

    /** Esistenza e nome del fornitore, indipendenti dagli ordini nella finestra. */
    static final String SUPPLIER_BY_ID = """
            select s.id as "supplierId", s.name as "supplierName"
              from supplier s
             where s.id = cast(:supplierId as uuid)
            """;

    /** Incidenti degli ordini di B, raggruppati per tipo: una query, non una per tipo. */
    static final String INCIDENTS_BY_TYPE = """
            select i.type as "incidentType", count(*) as "incidentCount"
              from incident i
              join purchase_order o on o.id = i.purchase_order_id
             where o.supplier_id = cast(:supplierId as uuid)
               and o.status = 'APPROVED'
               and o.approved_at >= :fromInstant
               and o.approved_at < :toExclusive
             group by i.type
            """;
}

