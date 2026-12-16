package com.supplierops.offer.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.offer.domain.Offer;
import com.supplierops.offer.domain.OfferStatus;

/**
 * Accesso alle offerte.
 *
 * <p>Quattro query con lo stesso schema: il fornitore arriva sempre con un {@code join fetch},
 * perché nome e stato servono in ogni rappresentazione, e l'ordinamento è nel database — per nome
 * del fornitore, che è anche l'ordine neutro del confronto.</p>
 *
 * <ul>
 *   <li>{@link #findForActor} applica l'ambito <strong>dentro la query</strong>: un'offerta che
 *       appartiene a una richiesta di un altro buyer produce lo stesso 404 di un identificativo
 *       inesistente;</li>
 *   <li>{@link #findByIdAndRfqId} serve alla selezione: l'offerta deve appartenere alla richiesta
 *       indicata nel percorso, altrimenti la richiesta è di un'altra persona;</li>
 *   <li>{@link #findByRfqIdAndStatusIn} restituisce le offerte da confrontare, con il filtro di
 *       stato fatto dal database invece che in memoria.</li>
 * </ul>
 *
 * <p>Le righe non vengono caricate qui: una seconda query le legge tutte insieme per le offerte
 * richieste, così il confronto non fa una query per offerta.</p>
 */
public interface OfferRepository extends JpaRepository<Offer, UUID> {

    /** Dice se il fornitore ha già risposto a questa richiesta di offerta. */
    boolean existsByRfqIdAndSupplierId(UUID rfqId, UUID supplierId);

    @Query("""
            select o from Offer o
              join fetch o.supplier s
             where o.rfq.id = :rfqId
             order by s.name asc, o.createdAt asc
            """)
    List<Offer> findByRfqIdWithSupplier(@Param("rfqId") UUID rfqId);

    @Query("""
            select o from Offer o
              join fetch o.supplier s
             where o.rfq.id = :rfqId
               and o.status in :statuses
             order by s.name asc, o.createdAt asc
            """)
    List<Offer> findByRfqIdAndStatusIn(@Param("rfqId") UUID rfqId,
                                       @Param("statuses") Collection<OfferStatus> statuses);

    /** {@code ownerId} nullo significa "tutte": la decisione spetta al service. */
    @Query("""
            select o from Offer o
              join fetch o.supplier s
              join fetch o.rfq r
             where o.id = :id
               and (:ownerId is null or r.createdBy = :ownerId)
            """)
    Optional<Offer> findForActor(@Param("id") UUID id, @Param("ownerId") UUID ownerId);

    /** Offerta di una richiesta precisa: un identificativo di un'altra richiesta non è selezionabile. */
    @Query("""
            select o from Offer o
              join fetch o.supplier s
              join fetch o.rfq r
             where o.id = :offerId
               and o.rfq.id = :rfqId
            """)
    Optional<Offer> findByIdAndRfqId(@Param("offerId") UUID offerId, @Param("rfqId") UUID rfqId);

    /**
     * Offerta prodotta da una chiave di idempotenza dell'intake, con fornitore e richiesta già
     * caricati: nome del fornitore, partita IVA e numero della richiesta servono al confronto.
     */
    @Query("""
            select o from Offer o
              join fetch o.supplier s
              join fetch o.rfq r
             where o.intakeReference = :intakeReference
            """)
    Optional<Offer> findByIntakeReference(@Param("intakeReference") String intakeReference);
}
