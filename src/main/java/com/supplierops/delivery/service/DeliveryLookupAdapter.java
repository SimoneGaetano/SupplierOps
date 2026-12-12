package com.supplierops.delivery.service;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.supplierops.delivery.repository.DeliveryRepository;
import com.supplierops.order.service.DeliveryLookup;

/**
 * Implementazione del port {@code DeliveryLookup} dichiarato dal modulo ordini.
 *
 * <p>È un bean separato da {@code DeliveryService} per una ragione precisa: {@code DeliveryService}
 * usa {@code PurchaseOrderService}, che a sua volta chiede questo port. Se fosse il service stesso a
 * implementarlo, Spring dovrebbe iniettare due bean che si aspettano a vicenda e
 * l'applicazione non partirebbe. L'adapter dipende solo dal repository delle consegne, quindi la
 * catena è unidirezionale: {@code order → DeliveryLookup → DeliveryRepository}.</p>
 */
@Component
public class DeliveryLookupAdapter implements DeliveryLookup {

    private final DeliveryRepository deliveryRepository;

    public DeliveryLookupAdapter(DeliveryRepository deliveryRepository) {
        this.deliveryRepository = deliveryRepository;
    }

    @Override
    public boolean hasDeliveries(UUID orderId) {
        return deliveryRepository.existsByPurchaseOrderId(orderId);
    }
}
