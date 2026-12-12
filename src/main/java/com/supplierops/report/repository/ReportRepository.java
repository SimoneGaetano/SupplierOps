package com.supplierops.report.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.supplierops.order.domain.PurchaseOrder;

/**
 * Lettura aggregata dei KPI per fornitore.
 *
 * <p><strong>Eccezione dichiarata al confine fra moduli.</strong> Le query qui sotto leggono in sola
 * lettura tabelle che appartengono a più moduli (ordini, righe, consegne, incidenti, fornitori).
 * Assemblare gli stessi numeri chiamando i moduli uno per uno produrrebbe una query per fornitore e
 * per metrica, cioè un costo che cresce con i dati invece che con la richiesta. Il modulo
 * {@code report} non scrive nulla e non riusa repository altrui: possiede le proprie query e le
 * proprie projection, e il tipo {@link PurchaseOrder} compare solo come radice dell'aggregazione,
 * non come entity gestita.</p>
 *
 * <p>Il numero di query non dipende dal numero di fornitori: l'elenco fa un'aggregazione più il
 * conteggio della paginazione, il dettaglio un'aggregazione, una ricerca del fornitore e un
 * raggruppamento degli incidenti per tipo.</p>
 */
public interface ReportRepository extends Repository<PurchaseOrder, UUID> {

    /**
     * Una riga per fornitore con almeno un ordine approvato nella finestra.
     *
     * <p>L'ordinamento è scritto nella query e il {@link Pageable} serve solo per pagina e
     * dimensione: passare al framework un ordinamento per {@code supplierName} lo farebbe tradurre
     * in una colonna dell'entity ordine, che non esiste. Per questo ci sono due metodi, uno per
     * direzione, invece di un ordinamento dinamico.</p>
     */
    @Query(value = ReportQueries.SUPPLIER_METRICS_ASCENDING,
            countQuery = ReportQueries.SUPPLIER_COUNT, nativeQuery = true)
    Page<SupplierMetricsProjection> findSupplierMetricsAscending(
            @Param("fromInstant") Instant fromInstant, @Param("toExclusive") Instant toExclusive,
            Pageable pageable);

    /** Come sopra, per nome del fornitore decrescente. */
    @Query(value = ReportQueries.SUPPLIER_METRICS_DESCENDING,
            countQuery = ReportQueries.SUPPLIER_COUNT, nativeQuery = true)
    Page<SupplierMetricsProjection> findSupplierMetricsDescending(
            @Param("fromInstant") Instant fromInstant, @Param("toExclusive") Instant toExclusive,
            Pageable pageable);

    /** Le stesse metriche per un solo fornitore: nessuna riga se non ha ordini nella finestra. */
    @Query(value = ReportQueries.SUPPLIER_METRICS_FOR, nativeQuery = true)
    List<SupplierMetricsProjection> findSupplierMetricsFor(@Param("supplierId") String supplierId,
                                                           @Param("fromInstant") Instant fromInstant,
                                                           @Param("toExclusive") Instant toExclusive);

    /** Fornitore indipendente dagli ordini: serve a distinguere "non esiste" da "nessun dato". */
    @Query(value = ReportQueries.SUPPLIER_BY_ID, nativeQuery = true)
    Optional<SupplierNameProjection> findSupplier(@Param("supplierId") String supplierId);

    /** Incidenti degli ordini approvati del fornitore, raggruppati per tipo. */
    @Query(value = ReportQueries.INCIDENTS_BY_TYPE, nativeQuery = true)
    List<IncidentTypeCountProjection> findIncidentsByType(@Param("supplierId") String supplierId,
                                                          @Param("fromInstant") Instant fromInstant,
                                                          @Param("toExclusive") Instant toExclusive);
}
