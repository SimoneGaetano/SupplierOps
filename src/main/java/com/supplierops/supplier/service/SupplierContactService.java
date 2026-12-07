package com.supplierops.supplier.service;

import java.util.Objects;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.DuplicatePrimaryContactException;
import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.supplier.domain.Supplier;
import com.supplierops.supplier.domain.SupplierContact;
import com.supplierops.supplier.dto.CreateSupplierContactRequest;
import com.supplierops.supplier.dto.SupplierContactResponse;
import com.supplierops.supplier.dto.UpdateSupplierContactRequest;
import com.supplierops.supplier.repository.SupplierContactRepository;
import com.supplierops.supplier.repository.SupplierRepository;

/**
 * Casi d'uso sui contatti del fornitore: creazione, modifica e cancellazione.
 *
 * <p>Qui vive l'invariante "al più un contatto primario per fornitore". Impostare un nuovo primario
 * toglie il flag al precedente <strong>prima</strong> di alzare il nuovo: l'ordine conta, perché
 * l'indice unico parziale del database rifiuterebbe due righe primarie nello stesso istante. Il
 * vincolo del database resta come ultima difesa contro due richieste concorrenti: in quel caso la
 * violazione viene tradotta in un 409 con codice dedicato.</p>
 *
 * <p>La cancellazione è fisica ed è l'unica ammessa nel dominio: un contatto è un recapito, non un
 * fatto storico, e non è referenziato da RFQ, offerte o ordini.</p>
 */
@Service
public class SupplierContactService {

    private final SupplierRepository supplierRepository;
    private final SupplierContactRepository contactRepository;
    private final SupplierContactMapper mapper;

    public SupplierContactService(SupplierRepository supplierRepository,
                                  SupplierContactRepository contactRepository,
                                  SupplierContactMapper mapper) {
        this.supplierRepository = supplierRepository;
        this.contactRepository = contactRepository;
        this.mapper = mapper;
    }

    @Transactional
    public SupplierContactResponse add(UUID supplierId, CreateSupplierContactRequest request) {
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Fornitore non trovato"));
        SupplierContact contact = new SupplierContact(supplier, request.fullName().trim(),
                request.email().trim());
        contact.changePhone(textOrNull(request.phone()));
        contact.changeJobTitle(textOrNull(request.jobTitle()));
        contact = contactRepository.save(contact);
        if (Boolean.TRUE.equals(request.primaryContact())) {
            promoteToPrimary(supplierId, contact);
        }
        return mapper.toResponse(contact);
    }

    @Transactional
    public SupplierContactResponse update(UUID supplierId, UUID contactId,
                                          UpdateSupplierContactRequest request) {
        SupplierContact contact = getContact(supplierId, contactId);
        if (request.fullName() != null) {
            contact.changeFullName(request.fullName().trim());
        }
        if (request.email() != null) {
            contact.changeEmail(request.email().trim());
        }
        if (request.phone() != null) {
            contact.changePhone(textOrNull(request.phone()));
        }
        if (request.jobTitle() != null) {
            contact.changeJobTitle(textOrNull(request.jobTitle()));
        }
        if (request.primaryContact() != null) {
            if (request.primaryContact()) {
                promoteToPrimary(supplierId, contact);
            } else {
                contact.setPrimaryContact(false);
                contact = saveAndFlush(contact);
            }
        }
        return mapper.toResponse(contact);
    }

    /** Cancellazione fisica: il contatto non ha storico e non è referenziato da altri documenti. */
    @Transactional
    public void delete(UUID supplierId, UUID contactId) {
        contactRepository.delete(getContact(supplierId, contactId));
    }

    /**
     * Contatto del fornitore indicato: un id di un altro fornitore è indistinguibile da un id
     * inesistente e produce lo stesso 404.
     */
    private SupplierContact getContact(UUID supplierId, UUID contactId) {
        return contactRepository.findByIdAndSupplierId(contactId, supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Contatto non trovato"));
    }

    /**
     * Rende {@code contact} il primario del fornitore.
     *
     * <p>Il flush dopo la rimozione del flag precedente rende deterministico l'ordine degli
     * {@code update}: senza di esso Hibernate potrebbe eseguire prima il nuovo {@code true} e
     * incappare nell'indice unico parziale.</p>
     */
    private void promoteToPrimary(UUID supplierId, SupplierContact contact) {
        clearPrimary(supplierId, contact.getId());
        contact.setPrimaryContact(true);
        saveAndFlush(contact);
    }

    private void clearPrimary(UUID supplierId, UUID keepId) {
        contactRepository.findBySupplierIdAndPrimaryContactTrue(supplierId)
                .filter(current -> !Objects.equals(current.getId(), keepId))
                .ifPresent(current -> {
                    current.setPrimaryContact(false);
                    saveAndFlush(current);
                });
    }

    /**
     * Scrittura con flush immediato, così la violazione dell'indice unico parziale viene tradotta
     * subito in un errore di dominio invece di emergere a fine transazione come errore generico.
     */
    private SupplierContact saveAndFlush(SupplierContact contact) {
        try {
            return contactRepository.saveAndFlush(contact);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicatePrimaryContactException();
        }
    }

    private static String textOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
