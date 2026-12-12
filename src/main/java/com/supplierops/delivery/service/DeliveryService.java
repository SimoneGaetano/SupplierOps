package com.supplierops.delivery.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.common.security.RecordScope;
import com.supplierops.delivery.domain.Delivery;
import com.supplierops.delivery.domain.DeliveryLine;
import com.supplierops.delivery.dto.CreateDeliveryRequest;
import com.supplierops.delivery.dto.DeliveryDetailResponse;
import com.supplierops.delivery.dto.DeliveryLineRequest;
import com.supplierops.delivery.dto.DeliverySummaryResponse;
import com.supplierops.delivery.repository.DeliveryLineRepository;
import com.supplierops.delivery.repository.DeliveryRepository;
import com.supplierops.order.domain.PurchaseOrder;
import com.supplierops.order.domain.PurchaseOrderLine;
import com.supplierops.order.service.PurchaseOrderService;

/**
 * Casi d'uso sulle consegne: registrare ciò che arriva e rileggerlo.
 *
 * <p>Tre regole governano il modulo:</p>
 * <ul>
 *   <li>si consegna solo su un ordine <strong>approvato</strong>: prima nessuno ha autorizzato
 *       l'acquisto;</li>
 *   <li>la quantità <strong>cumulata</strong> di una riga non supera quella ordinata. Non esiste
 *       tolleranza: il tentativo risponde 409 e non scrive nulla;</li>
 *   <li>l'adempimento dell'ordine <strong>non si sceglie</strong>: si ricava dalle quantità dopo
 *       l'aggiornamento, nella stessa transazione.</li>
 * </ul>
 *
 * <p>Il limite cumulato non è un vincolo della singola riga, quindi il database da solo non
 * basterebbe: due consegne simultanee leggerebbero lo stesso valore di partenza e lo supererebbero
 * entrambe. La registrazione prende perciò un <strong>lock sull'ordine</strong> e legge le righe solo
 * dopo averlo ottenuto; il {@code check} su {@code quantity_received ≤ quantity_ordered} resta
 * l'ultima difesa. L'ordine si legge dal caso d'uso pubblico di {@link PurchaseOrderService}: un
 * modulo non usa i repository di un altro.</p>
 */
@Service
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final DeliveryLineRepository lineRepository;
    private final PurchaseOrderService purchaseOrderService;
    private final DeliveryMapper mapper;
    private final Clock clock;

    public DeliveryService(DeliveryRepository deliveryRepository,
                           DeliveryLineRepository lineRepository,
                           PurchaseOrderService purchaseOrderService,
                           DeliveryMapper mapper,
                           Clock clock) {
        this.deliveryRepository = deliveryRepository;
        this.lineRepository = lineRepository;
        this.purchaseOrderService = purchaseOrderService;
        this.mapper = mapper;
        this.clock = clock;
    }

    /**
     * Registra una consegna, totale o parziale.
     *
     * <p>L'ordine viene bloccato per primo, poi si leggono le righe: invertire i due passi
     * significherebbe calcolare le quantità su dati che un'altra consegna può aver già cambiato.
     * Le quantità si applicano <strong>tutte</strong> prima di scrivere i documenti, quindi un
     * rifiuto su una riga non lascia una consegna a metà.</p>
     *
     * @param orderId ordine consegnato
     * @param request righe consegnate e nota facoltativa
     * @param actor utente che registra: diventa {@code received_by}
     * @return la consegna appena registrata, con le righe
     * @throws ResourceNotFoundException se l'ordine o una riga non esistono o sono fuori ambito
     * @throws com.supplierops.common.error.OrderNotDeliverableException se l'ordine non è approvato
     * @throws com.supplierops.common.error.QuantityExceedsOrderedException se una riga supererebbe
     *     la quantità ordinata
     */
    @Transactional
    public DeliveryDetailResponse create(UUID orderId, CreateDeliveryRequest request,
                                         CurrentActor actor) {
        PurchaseOrder order = purchaseOrderService.beginDelivery(orderId, actor);
        List<PurchaseOrderLine> orderLines = purchaseOrderService.linesOf(order.getId());
        Map<UUID, PurchaseOrderLine> orderLinesById = new LinkedHashMap<>();
        for (PurchaseOrderLine orderLine : orderLines) {
            orderLinesById.put(orderLine.getId(), orderLine);
        }

        List<DeliveryLineRequest> requested = request.lines();
        requireDistinctLines(requested);
        // Prima le quantità: se una supera l'ordinato l'eccezione ferma tutto prima di ogni insert.
        for (DeliveryLineRequest line : requested) {
            PurchaseOrderLine orderLine = orderLinesById.get(line.purchaseOrderLineId());
            if (orderLine == null) {
                throw new ResourceNotFoundException("Riga d'ordine non trovata");
            }
            orderLine.receive(line.quantity());
        }

        Delivery delivery = new Delivery(order, Instant.now(clock), actor.id(),
                textOrNull(request.note()));
        // La consegna viene scritta subito: le righe hanno una foreign key verso di lei.
        deliveryRepository.saveAndFlush(delivery);

        List<DeliveryLine> lines = new ArrayList<>();
        for (DeliveryLineRequest line : requested) {
            lines.add(new DeliveryLine(delivery, orderLinesById.get(line.purchaseOrderLineId()),
                    line.quantity(), textOrNull(line.note())));
        }
        lineRepository.saveAll(lines);

        // L'adempimento si ricava dalle quantità appena lette, non da un valore precedente.
        order.refreshFulfillment(orderLines);
        return mapper.toDetail(delivery, lines);
    }

    /** Consegne di un ordine, dalla più recente; l'ordine deve stare nell'ambito dell'attore. */
    @Transactional(readOnly = true)
    public List<DeliverySummaryResponse> list(UUID orderId, CurrentActor actor) {
        purchaseOrderService.requireForActor(orderId, actor);
        List<Delivery> deliveries =
                deliveryRepository.findByOrderForActor(orderId, RecordScope.ownerId(actor));
        if (deliveries.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<DeliveryLine>> linesByDelivery = lineRepository
                .findByDeliveryIds(deliveries.stream().map(Delivery::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(line -> line.getDelivery().getId()));
        List<DeliverySummaryResponse> summaries = new ArrayList<>();
        for (Delivery delivery : deliveries) {
            List<DeliveryLine> lines = linesByDelivery.getOrDefault(delivery.getId(), List.of());
            BigDecimal totalQuantity = lines.stream()
                    .map(DeliveryLine::getQuantityDelivered)
                    .reduce(BigDecimal.ZERO.setScale(4), BigDecimal::add);
            summaries.add(mapper.toSummary(delivery, lines.size(), totalQuantity));
        }
        return summaries;
    }

    /** Dettaglio di una consegna; fuori ambito la risposta è la stessa di una consegna inesistente. */
    @Transactional(readOnly = true)
    public DeliveryDetailResponse get(UUID deliveryId, CurrentActor actor) {
        Delivery delivery = deliveryRepository.findForActor(deliveryId, RecordScope.ownerId(actor))
                .orElseThrow(() -> new ResourceNotFoundException("Consegna non trovata"));
        return mapper.toDetail(delivery, lineRepository.findDetailedByDeliveryId(deliveryId));
    }

    /**
     * Consegna di un ordine specifico, per gli altri moduli.
     *
     * <p>Un incidente può riferirsi solo a una consegna dello stesso ordine: questo caso d'uso è il
     * controllo che le foreign key da sole non possono esprimere.</p>
     *
     * @param orderId ordine della contestazione
     * @param deliveryId consegna indicata dal client
     * @param actor utente autenticato, per l'ambito
     * @return la consegna come entità gestita
     * @throws ResourceNotFoundException se non esiste, è di un altro ordine o è fuori ambito
     */
    @Transactional(readOnly = true)
    public Delivery requireOfOrder(UUID orderId, UUID deliveryId, CurrentActor actor) {
        return deliveryRepository
                .findForActorInOrder(deliveryId, orderId, RecordScope.ownerId(actor))
                .orElseThrow(() -> new ResourceNotFoundException("Consegna non trovata"));
    }

    /**
     * Riga di consegna di un ordine specifico, per gli altri moduli.
     *
     * @param orderId ordine della contestazione
     * @param deliveryLineId riga di consegna indicata dal client
     * @param actor utente autenticato, per l'ambito
     * @return la riga come entità gestita
     * @throws ResourceNotFoundException se non esiste, è di un altro ordine o è fuori ambito
     */
    @Transactional(readOnly = true)
    public DeliveryLine requireLineOfOrder(UUID orderId, UUID deliveryLineId, CurrentActor actor) {
        return lineRepository
                .findForActorInOrder(deliveryLineId, orderId, RecordScope.ownerId(actor))
                .orElseThrow(() -> new ResourceNotFoundException("Riga di consegna non trovata"));
    }

    /**
     * La stessa riga d'ordine una volta sola per consegna: due righe da sommare renderebbero
     * ambigua la registrazione (e il vincolo unico del database arriverebbe alla fine).
     */
    private static void requireDistinctLines(List<DeliveryLineRequest> lines) {
        Set<UUID> seen = new HashSet<>();
        for (DeliveryLineRequest line : lines) {
            if (line.purchaseOrderLineId() != null && !seen.add(line.purchaseOrderLineId())) {
                throw new InvalidRequestException("lines",
                        "La stessa riga dell'ordine compare più volte nella consegna");
            }
        }
    }

    /** Una nota di soli spazi non è una nota: si salva {@code null}. */
    private static String textOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

