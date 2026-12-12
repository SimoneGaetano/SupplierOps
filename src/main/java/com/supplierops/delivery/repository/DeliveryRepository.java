package com.supplierops.delivery.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.delivery.domain.Delivery;

/**
 * Accesso alle consegne.
 *
 * <p>L'ambito non si applica alla consegna ma all'<strong>ordine</strong> a cui appartiene: le
 * consegne sono una sotto-risorsa dell'ordine, quindi il filtro è su
 * {@code purchase_order.created_by} e sta nella query. Fuori ambito la risposta è la stessa di un
 * identificativo inesistente: un buyer non deve poter capire se una consegna esiste.</p>
 *
 * <p>Il {@code join fetch} sull'ordine serve in ogni rappresentazione: numero dell'ordine e data
 * della consegna compaiono sia nella lista sia nel dettaglio.</p>
 */
public interface DeliveryRepository extends JpaRepository<Delivery, UUID> {

    /** Consegne di un ordine, dalla più recente; l'ordine è già stato verificato dal service. */
    @Query("""
            select d from Delivery d
              join fetch d.purchaseOrder o
             where o.id = :orderId
               and (:ownerId is null or o.createdBy = :ownerId)
             order by d.deliveredAt desc, d.id asc
            """)
    List<Delivery> findByOrderForActor(@Param("orderId") UUID orderId,
                                       @Param("ownerId") UUID ownerId);

    /** Dettaglio di una consegna, nei limiti dell'ambito dell'ordine. */
    @Query("""
            select d from Delivery d
              join fetch d.purchaseOrder o
             where d.id = :id
               and (:ownerId is null or o.createdBy = :ownerId)
            """)
    Optional<Delivery> findForActor(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    /**
     * Consegna di un ordine specifico: serve agli incidenti, che devono poter collegare solo
     * consegne dello stesso ordine.
     */
    @Query("""
            select d from Delivery d
              join fetch d.purchaseOrder o
             where d.id = :id
               and o.id = :orderId
               and (:ownerId is null or o.createdBy = :ownerId)
            """)
    Optional<Delivery> findForActorInOrder(@Param("id") UUID id, @Param("orderId") UUID orderId,
                                           @Param("ownerId") UUID ownerId);
}
