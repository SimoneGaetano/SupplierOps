package com.supplierops.offer.repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.offer.domain.OfferLine;

/**
 * Accesso alle righe d'offerta.
 *
 * <p>Le righe servono sempre insieme al prodotto e alla riga della richiesta di offerta (per
 * leggere la quantità, che non è copiata nell'offerta): due {@code join fetch} evitano una query
 * per riga. Le due varianti coprono il dettaglio di una sola offerta e il confronto di tutte le
 * offerte di una richiesta, che è il caso in cui un caricamento pigro farebbe N+1.</p>
 */
public interface OfferLineRepository extends JpaRepository<OfferLine, UUID> {

    @Query("""
            select l from OfferLine l
              join fetch l.rfqLine rl
              join fetch rl.product p
             where l.offer.id = :offerId
             order by p.name asc, p.sku asc
            """)
    List<OfferLine> findDetailedByOfferId(@Param("offerId") UUID offerId);

    @Query("""
            select l from OfferLine l
              join fetch l.rfqLine rl
              join fetch rl.product p
             where l.offer.id in :offerIds
             order by p.name asc, p.sku asc
            """)
    List<OfferLine> findDetailedByOfferIdIn(@Param("offerIds") Collection<UUID> offerIds);

    /**
     * Sostituzione in blocco delle righe di una bozza: la cancellazione avviene come istruzione
     * unica prima degli inserimenti, quindi il vincolo {@code unique (offer_id, rfq_line_id)} non
     * entra in conflitto con le righe che restano.
     */
    @Modifying(flushAutomatically = true)
    @Query("delete from OfferLine l where l.offer.id = :offerId")
    int deleteByOfferId(@Param("offerId") UUID offerId);
}
