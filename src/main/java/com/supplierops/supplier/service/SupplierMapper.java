package com.supplierops.supplier.service;

import java.util.List;

import org.springframework.stereotype.Component;

import com.supplierops.supplier.domain.Supplier;
import com.supplierops.supplier.dto.SupplierContactResponse;
import com.supplierops.supplier.dto.SupplierDetailResponse;
import com.supplierops.supplier.dto.SupplierResponse;

/**
 * Conversione entity → DTO del modulo fornitori.
 *
 * <p>Sta nel service, non nel controller: il controller resta sottile e non conosce la forma
 * dell'entity. Il dettaglio è un tipo diverso dalla lista perché contiene i contatti, che nella
 * lista non vengono caricati.</p>
 */
@Component
public class SupplierMapper {

    public SupplierResponse toResponse(Supplier supplier) {
        return new SupplierResponse(supplier.getId(), supplier.getName(), supplier.getVatNumber(),
                supplier.getEmail(), supplier.getPhone(), supplier.getAddressLine(), supplier.getCity(),
                supplier.getPostalCode(), supplier.getCountryCode(), supplier.isActive(),
                supplier.getCreatedAt(), supplier.getUpdatedAt());
    }

    public SupplierDetailResponse toDetail(Supplier supplier, List<SupplierContactResponse> contacts) {
        return new SupplierDetailResponse(supplier.getId(), supplier.getName(), supplier.getVatNumber(),
                supplier.getEmail(), supplier.getPhone(), supplier.getAddressLine(), supplier.getCity(),
                supplier.getPostalCode(), supplier.getCountryCode(), supplier.isActive(),
                supplier.getCreatedAt(), supplier.getUpdatedAt(), contacts);
    }
}
