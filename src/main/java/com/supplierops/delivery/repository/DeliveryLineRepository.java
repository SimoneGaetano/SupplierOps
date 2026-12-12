package com.supplierops.delivery.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.delivery.domain.DeliveryLine;

/**
 * Accesso alle righe di consegna.
 *
 * <p>Le righe si leggono insieme alla riga d'ordine e al prodotto: il dettaglio mostra descrizione e
 * SKU, e con due {@code join fetch} si evita una query per riga. L'ordinamento è nel database, per
 * nome e SKU, così due letture danno lo stesso risultato.</p>
 *
 * <p>Non esiste un metodo di cancellazione: una riga di consegna è un fatto registrato.</p>
 */
public interface DeliveryLineRepository extends JpaRepository<DeliveryLine, UUID> {

    /** Righe di una consegna, con riga d'ordine e prodotto già caricati. */
    @Query("""
            select l from DeliveryLine l
              join fetch l.purchaseOrderLine ol
              join fetch ol.product p
             where l.delivery.id = :deliveryId
             order by p.name asc, p.sku asc
            """)
    List<DeliveryLine> findDetailedByDeliveryId(@Param("deliveryId") UUID deliveryId);

    /**
     * Righe delle consegne indicate in una sola query.
     *
     * <p>Serve alla lista delle consegne di un ordine, che riporta per ogni consegna il numero di
     * righe e la quantità totale: caricarli consegna per consegna sarebbe una query per elemento
     * della pagina, quindi si leggono tutti insieme e si raggruppano in memoria.</p>
     */
    @Query("""
            select l from DeliveryLine l
             where l.delivery.id in :deliveryIds
            """)
    List<DeliveryLine> findByDeliveryIds(@Param("deliveryIds") Collection<UUID> deliveryIds);

    /**
     * Riga di consegna di un ordine specifico: serve agli incidenti, che possono contestare una
     * singola riga solo se appartiene all'ordine indicato.
     */
    @Query("""
            select l from DeliveryLine l
              join fetch l.delivery d
              join fetch d.purchaseOrder o
             where l.id = :id
               and o.id = :orderId
               and (:ownerId is null or o.createdBy = :ownerId)
            """)
    Optional<DeliveryLine> findForActorInOrder(@Param("id") UUID id,
                                               @Param("orderId") UUID orderId,
                                               @Param("ownerId") UUID ownerId);
}
