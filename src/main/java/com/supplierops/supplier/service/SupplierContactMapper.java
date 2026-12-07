package com.supplierops.supplier.service;

import org.springframework.stereotype.Component;

import com.supplierops.supplier.domain.SupplierContact;
import com.supplierops.supplier.dto.SupplierContactResponse;

/** Conversione entity → DTO dei contatti del fornitore. */
@Component
public class SupplierContactMapper {

    public SupplierContactResponse toResponse(SupplierContact contact) {
        return new SupplierContactResponse(contact.getId(), contact.getFullName(), contact.getEmail(),
                contact.getPhone(), contact.getJobTitle(), contact.isPrimaryContact(),
                contact.getCreatedAt());
    }
}
