package com.supplierops.supplier.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.supplier.domain.Supplier;
import com.supplierops.supplier.domain.SupplierContact;
import com.supplierops.supplier.dto.CreateSupplierContactRequest;
import com.supplierops.supplier.dto.SupplierContactResponse;
import com.supplierops.supplier.dto.UpdateSupplierContactRequest;
import com.supplierops.supplier.repository.SupplierContactRepository;
import com.supplierops.supplier.repository.SupplierRepository;

/**
 * Invariante del contatto primario, senza database (repository mockati).
 *
 * <p>Il test fissa il comportamento che il vincolo del database non può esprimere da solo:
 * <em>quale</em> contatto resta primario. L'ordine delle scritture conta — prima si toglie il flag
 * al precedente, poi si alza il nuovo — perché l'indice unico parziale rifiuterebbe due primari
 * nello stesso istante.</p>
 */
@ExtendWith(MockitoExtension.class)
class SupplierContactServiceTest {

    @Mock
    private SupplierRepository supplierRepository;

    @Mock
    private SupplierContactRepository contactRepository;

    private SupplierContactService service;
    private Supplier supplier;
    private UUID supplierId;

    @BeforeEach
    void setUp() {
        service = new SupplierContactService(supplierRepository, contactRepository,
                new SupplierContactMapper());
        supplier = new Supplier("Acme", "IT12345678901", "IT");
        supplierId = UUID.randomUUID();
    }

    @Test
    void newPrimaryTakesTheFlagFromThePreviousOne() {
        SupplierContact previous = contact("Mario Rossi", true);
        stubSave();
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.of(supplier));
        when(contactRepository.findBySupplierIdAndPrimaryContactTrue(supplierId))
                .thenReturn(Optional.of(previous));

        SupplierContactResponse response = service.add(supplierId,
                new CreateSupplierContactRequest("Lucia Bianchi", "lucia@example.com", null, null, true));

        assertThat(response.primaryContact()).isTrue();
        assertThat(previous.isPrimaryContact()).isFalse();
        verify(contactRepository).saveAndFlush(previous);
    }

    @Test
    void contactWithoutPrimaryFlagLeavesTheCurrentPrimaryAlone() {
        when(contactRepository.save(any(SupplierContact.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.of(supplier));

        SupplierContactResponse response = service.add(supplierId,
                new CreateSupplierContactRequest("Lucia Bianchi", "lucia@example.com", null, null, null));

        assertThat(response.primaryContact()).isFalse();
        verify(contactRepository, never()).findBySupplierIdAndPrimaryContactTrue(any());
        verify(contactRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateCanPromoteAnotherContact() {
        SupplierContact target = contact("Lucia Bianchi", false);
        SupplierContact previous = contact("Mario Rossi", true);
        when(contactRepository.findByIdAndSupplierId(target.getId(), supplierId))
                .thenReturn(Optional.of(target));
        when(contactRepository.findBySupplierIdAndPrimaryContactTrue(supplierId))
                .thenReturn(Optional.of(previous));
        when(contactRepository.saveAndFlush(any(SupplierContact.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SupplierContactResponse response = service.update(supplierId, target.getId(),
                new UpdateSupplierContactRequest(null, null, null, null, true));

        assertThat(response.primaryContact()).isTrue();
        assertThat(previous.isPrimaryContact()).isFalse();
    }

    @Test
    void updateCanRemoveThePrimaryFlagLeavingNoPrimary() {
        SupplierContact target = contact("Lucia Bianchi", true);
        when(contactRepository.findByIdAndSupplierId(target.getId(), supplierId))
                .thenReturn(Optional.of(target));
        when(contactRepository.saveAndFlush(any(SupplierContact.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SupplierContactResponse response = service.update(supplierId, target.getId(),
                new UpdateSupplierContactRequest(null, null, null, null, false));

        assertThat(response.primaryContact()).isFalse();
    }

    @Test
    void contactOfAnotherSupplierIsNotFound() {
        UUID contactId = UUID.randomUUID();
        when(contactRepository.findByIdAndSupplierId(contactId, supplierId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(supplierId, contactId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void contactForAnUnknownSupplierIsNotFound() {
        when(supplierRepository.findById(supplierId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.add(supplierId,
                new CreateSupplierContactRequest("Lucia Bianchi", "lucia@example.com", null, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    /** Il contatto nasce senza id: JPA lo assegna al persist, qui lo simuliamo. */
    private SupplierContact contact(String fullName, boolean primary) {
        SupplierContact contact = new SupplierContact(supplier, fullName,
                fullName.toLowerCase().replace(' ', '.') + "@example.com");
        contact.setPrimaryContact(primary);
        ReflectionTestUtils.setField(contact, "id", UUID.randomUUID());
        return contact;
    }

    private void stubSave() {
        when(contactRepository.save(any(SupplierContact.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(contactRepository.saveAndFlush(any(SupplierContact.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }
}
