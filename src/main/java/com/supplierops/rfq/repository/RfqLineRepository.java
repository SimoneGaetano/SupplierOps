package com.supplierops.rfq.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.rfq.domain.RfqLine;

/**
 * Accesso alle righe della richiesta di offerta.
 *
 * <p>Il dettaglio e il controllo di invio caricano le righe con il prodotto in un solo
 * {@code join fetch}: senza, ogni riga provocherebbe una query aggiuntiva per leggere nome e unità
 * di misura del prodotto. L'ordinamento è nel database, così il JSON è sempre uguale.</p>
 */
public interface RfqLineRepository extends JpaRepository<RfqLine, UUID> {

    @Query("""
            select l from RfqLine l
              join fetch l.product p
             where l.rfq.id = :rfqId
             order by p.name asc, p.sku asc
            """)
    List<RfqLine> findDetailedByRfqId(@Param("rfqId") UUID rfqId);

    /**
     * Sostituzione in blocco delle righe di una bozza. La cancellazione avviene come istruzione
     * unica prima degli inserimenti, quindi il vincolo {@code unique (rfq_id, product_id)} non
     * entra in conflitto con le righe che restano.
     */
    @Modifying(flushAutomatically = true)
    @Query("delete from RfqLine l where l.rfq.id = :rfqId")
    int deleteByRfqId(@Param("rfqId") UUID rfqId);
}
