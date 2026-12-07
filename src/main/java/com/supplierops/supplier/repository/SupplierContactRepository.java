package com.supplierops.supplier.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.supplierops.supplier.domain.SupplierContact;

/**
 * Accesso ai contatti del fornitore.
 *
 * <p>Le ricerche per id passano sempre anche dal fornitore: un contatto si legge, si modifica e si
 * cancella solo attraverso il fornitore a cui appartiene, quindi un id di un altro fornitore è un
 * 404 e non un accesso trasversale.</p>
 */
public interface SupplierContactRepository extends JpaRepository<SupplierContact, UUID> {

    /** Elenco dei contatti di un fornitore, ordinato per nome per avere un JSON deterministico. */
    List<SupplierContact> findBySupplierIdOrderByFullNameAsc(UUID supplierId);

    Optional<SupplierContact> findByIdAndSupplierId(UUID id, UUID supplierId);

    /** Al più un risultato: l'indice unico parziale del database impedisce due primari. */
    Optional<SupplierContact> findBySupplierIdAndPrimaryContactTrue(UUID supplierId);
}
