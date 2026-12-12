package com.supplierops.incident.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.incident.domain.Incident;
import com.supplierops.incident.domain.IncidentStatus;
import com.supplierops.incident.domain.IncidentType;

/**
 * Accesso alle contestazioni.
 *
 * <p>L'ambito è quello dell'<strong>ordine</strong>: un incidente è una sotto-risorsa
 * dell'ordine, quindi il filtro è su {@code purchase_order.created_by} e sta nella query. Un
 * incidente di un ordine altrui produce lo stesso 404 di un identificativo inesistente, e
 * nell'elenco semplicemente non compare.</p>
 *
 * <p>I filtri sono tutti facoltativi ({@code :param is null or …}): una sola query serve la lista
 * generale, la lista di un ordine e le combinazioni di stato e tipo, senza cinque varianti da
 * mantenere allineate.</p>
 */
public interface IncidentRepository extends JpaRepository<Incident, UUID> {

    /** Elenco paginato con filtri facoltativi per ordine, stato e tipo. */
    @Query("""
            select i from Incident i
              join fetch i.purchaseOrder o
             where (:orderId is null or o.id = :orderId)
               and (:status is null or i.status = :status)
               and (:type is null or i.type = :type)
               and (:ownerId is null or o.createdBy = :ownerId)
            """)
    Page<Incident> search(@Param("orderId") UUID orderId,
                          @Param("status") IncidentStatus status,
                          @Param("type") IncidentType type,
                          @Param("ownerId") UUID ownerId,
                          Pageable pageable);

    /** Incidenti di un ordine, dal più recente: l'elenco di una sotto-risorsa non è paginato. */
    @Query("""
            select i from Incident i
              join fetch i.purchaseOrder o
             where o.id = :orderId
               and (:ownerId is null or o.createdBy = :ownerId)
             order by i.openedAt desc, i.id asc
            """)
    List<Incident> findByOrderForActor(@Param("orderId") UUID orderId,
                                       @Param("ownerId") UUID ownerId);

    /** Dettaglio, azioni di chiusura comprese: fuori ambito la risposta è un 404. */
    @Query("""
            select i from Incident i
              join fetch i.purchaseOrder o
             where i.id = :id
               and (:ownerId is null or o.createdBy = :ownerId)
            """)
    Optional<Incident> findForActor(@Param("id") UUID id, @Param("ownerId") UUID ownerId);
}
