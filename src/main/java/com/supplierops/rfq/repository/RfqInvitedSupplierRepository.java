package com.supplierops.rfq.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.supplierops.rfq.domain.RfqInvitedSupplier;
import com.supplierops.rfq.domain.RfqInvitedSupplierId;

/**
 * Accesso ai destinatari della richiesta di offerta.
 *
 * <p>Il fornitore arriva con un {@code join fetch}: l'elenco serve a mostrare nome e stato di ogni
 * invitato e, al momento dell'invio, a verificare che siano tutti attivi. L'ordinamento per nome
 * rende il JSON deterministico.</p>
 */
public interface RfqInvitedSupplierRepository
        extends JpaRepository<RfqInvitedSupplier, RfqInvitedSupplierId> {

    @Query("""
            select i from RfqInvitedSupplier i
              join fetch i.supplier s
             where i.id.rfqId = :rfqId
             order by s.name asc
            """)
    List<RfqInvitedSupplier> findDetailedByRfqId(@Param("rfqId") UUID rfqId);

    /** Sostituzione in blocco degli invitati di una bozza, prima degli inserimenti. */
    @Modifying(flushAutomatically = true)
    @Query("delete from RfqInvitedSupplier i where i.id.rfqId = :rfqId")
    int deleteByRfqId(@Param("rfqId") UUID rfqId);
}
