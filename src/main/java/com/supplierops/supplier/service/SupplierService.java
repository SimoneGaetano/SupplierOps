package com.supplierops.supplier.service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.common.error.VatNumberAlreadyExistsException;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.common.search.SearchTerm;
import com.supplierops.supplier.domain.Supplier;
import com.supplierops.supplier.domain.VatNumber;
import com.supplierops.supplier.dto.CreateSupplierRequest;
import com.supplierops.supplier.dto.SupplierContactResponse;
import com.supplierops.supplier.dto.SupplierDetailResponse;
import com.supplierops.supplier.dto.SupplierResponse;
import com.supplierops.supplier.dto.UpdateSupplierRequest;
import com.supplierops.supplier.repository.SupplierContactRepository;
import com.supplierops.supplier.repository.SupplierRepository;

/**
 * Casi d'uso sull'anagrafica fornitori: creazione, ricerca, dettaglio e modifica.
 *
 * <p>Il service è il punto in cui vivono le regole (partita IVA normalizzata e unica, campi
 * obbligatori sempre valorizzati, stato di attività) e i confini transazionali. Il controller non
 * conosce le entity.</p>
 *
 * <p>La disattivazione è una modifica come le altre: {@code active = false} non nasconde il
 * fornitore alla lettura e non tocca i contatti; sono i flussi futuri (inviti in RFQ, offerte) a
 * dover escludere i fornitori inattivi.</p>
 */
@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final SupplierContactRepository contactRepository;
    private final SupplierMapper supplierMapper;
    private final SupplierContactMapper contactMapper;

    public SupplierService(SupplierRepository supplierRepository,
                           SupplierContactRepository contactRepository,
                           SupplierMapper supplierMapper,
                           SupplierContactMapper contactMapper) {
        this.supplierRepository = supplierRepository;
        this.contactRepository = contactRepository;
        this.supplierMapper = supplierMapper;
        this.contactMapper = contactMapper;
    }

    @Transactional
    public SupplierResponse create(CreateSupplierRequest request) {
        String vatNumber = validVatNumber(request.vatNumber());
        if (supplierRepository.existsByVatNumber(vatNumber)) {
            throw new VatNumberAlreadyExistsException(vatNumber);
        }
        Supplier supplier = new Supplier(request.name().trim(), vatNumber,
                request.countryCode().trim().toUpperCase(Locale.ROOT));
        supplier.changeEmail(textOrNull(request.email()));
        supplier.changePhone(textOrNull(request.phone()));
        supplier.changeAddressLine(textOrNull(request.addressLine()));
        supplier.changeCity(textOrNull(request.city()));
        supplier.changePostalCode(textOrNull(request.postalCode()));
        return supplierMapper.toResponse(supplierRepository.save(supplier));
    }

    /**
     * Ricerca paginata. {@code q} filtra su nome e partita IVA, {@code active} sullo stato; un
     * parametro assente non restringe il risultato.
     */
    @Transactional(readOnly = true)
    public PageResponse<SupplierResponse> list(Pageable pageable, String q, Boolean active) {
        return PageResponse.of(supplierRepository.search(SearchTerm.like(q), active, pageable)
                .map(supplierMapper::toResponse));
    }

    /** Dettaglio con i contatti: è l'unica risposta che li include. */
    @Transactional(readOnly = true)
    public SupplierDetailResponse get(UUID supplierId) {
        Supplier supplier = getById(supplierId);
        List<SupplierContactResponse> contacts = contactRepository
                .findBySupplierIdOrderByFullNameAsc(supplierId).stream()
                .map(contactMapper::toResponse)
                .toList();
        return supplierMapper.toDetail(supplier, contacts);
    }

    @Transactional
    public SupplierResponse update(UUID supplierId, UpdateSupplierRequest request) {
        Supplier supplier = getById(supplierId);
        if (request.name() != null) {
            supplier.rename(request.name().trim());
        }
        if (request.vatNumber() != null) {
            String vatNumber = validVatNumber(request.vatNumber());
            if (supplierRepository.existsByVatNumberAndIdNot(vatNumber, supplierId)) {
                throw new VatNumberAlreadyExistsException(vatNumber);
            }
            supplier.changeVatNumber(vatNumber);
        }
        if (request.email() != null) {
            supplier.changeEmail(textOrNull(request.email()));
        }
        if (request.phone() != null) {
            supplier.changePhone(textOrNull(request.phone()));
        }
        if (request.addressLine() != null) {
            supplier.changeAddressLine(textOrNull(request.addressLine()));
        }
        if (request.city() != null) {
            supplier.changeCity(textOrNull(request.city()));
        }
        if (request.postalCode() != null) {
            supplier.changePostalCode(textOrNull(request.postalCode()));
        }
        if (request.countryCode() != null) {
            supplier.changeCountryCode(request.countryCode().trim().toUpperCase(Locale.ROOT));
        }
        if (request.active() != null) {
            supplier.setActive(request.active());
        }
        return supplierMapper.toResponse(supplierRepository.save(supplier));
    }

    /**
     * Fornitore per id oppure 404.
     *
     * <p>Vale anche per i fornitori disattivati: la disattivazione non nasconde l'anagrafica, che
     * serve a leggere lo storico.</p>
     */
    @Transactional(readOnly = true)
    public Supplier getById(UUID supplierId) {
        return supplierRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Fornitore non trovato"));
    }

    /**
     * Fornitore per partita IVA, già normalizzata (spazi rimossi, maiuscolo).
     *
     * <p>È il modo con cui l'endpoint di intake riconosce il fornitore: il documento commerciale
     * porta la partita IVA, non un identificativo interno. Restituisce anche i fornitori
     * disattivati, perché la disattivazione è un dato da verificare, non un motivo per non
     * trovarli. L'entità resta gestita nella transazione del chiamante.</p>
     */
    @Transactional(readOnly = true)
    public Optional<Supplier> findByVatNumber(String vatNumber) {
        return supplierRepository.findByVatNumber(VatNumber.normalize(vatNumber));
    }

    /** Normalizza e verifica la partita IVA: il valore salvato è sempre quello controllato. */
    private static String validVatNumber(String rawVatNumber) {
        String normalized = VatNumber.normalize(rawVatNumber);
        VatNumber.requireValid(normalized);
        return normalized;
    }

    /** Testo facoltativo: la stringa vuota o di soli spazi diventa {@code null}. */
    private static String textOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
