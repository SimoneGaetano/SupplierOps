package com.supplierops.order.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.order.domain.PurchaseOrderLine;

/**
 * Accesso alle righe d'ordine.
 *
 * <p>Le righe si leggono sempre insieme al prodotto (per lo SKU nella risposta) e alla riga
 * dell'offerta di provenienza: due {@code join fetch} evitano una query per riga. L'ordinamento è
 * nel database, per nome e SKU del prodotto, così il dettaglio è identico a ogni lettura.</p>
 *
 * <p>Non esiste un metodo di cancellazione: le righe d'ordine non si sostituiscono e non si
 * eliminano. L'unico valore che cambierà è la quantità ricevuta, con la registrazione delle
 * consegne.</p>
 */
public interface PurchaseOrderLineRepository extends JpaRepository<PurchaseOrderLine, UUID> {

    @Query("""
            select l from PurchaseOrderLine l
              join fetch l.product p
              join fetch l.offerLine ol
             where l.purchaseOrder.id = :orderId
             order by p.name asc, p.sku asc
            """)
    List<PurchaseOrderLine> findDetailedByOrderId(@Param("orderId") UUID orderId);
}
