package com.supplierops.report.repository;

import java.util.UUID;

/** Identificativo e nome del fornitore: serve al dettaglio anche quando non ha ordini. */
public interface SupplierNameProjection {

    UUID getSupplierId();

    String getSupplierName();
}
