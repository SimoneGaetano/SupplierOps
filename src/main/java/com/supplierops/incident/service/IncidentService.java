package com.supplierops.incident.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.common.error.ResolutionNoteRequiredException;
import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.common.security.RecordScope;
import com.supplierops.delivery.domain.Delivery;
import com.supplierops.delivery.domain.DeliveryLine;
import com.supplierops.delivery.service.DeliveryService;
import com.supplierops.incident.domain.Incident;
import com.supplierops.incident.domain.IncidentStatus;
import com.supplierops.incident.domain.IncidentType;
import com.supplierops.incident.dto.CreateIncidentRequest;
import com.supplierops.incident.dto.IncidentDetailResponse;
import com.supplierops.incident.dto.IncidentResolutionRequest;
import com.supplierops.incident.dto.IncidentSummaryResponse;
import com.supplierops.incident.repository.IncidentRepository;
import com.supplierops.order.domain.PurchaseOrder;
import com.supplierops.order.service.PurchaseOrderService;

/**
 * Casi d'uso sulle contestazioni di procurement.
 *
 * <p>Un incidente <strong>documenta</strong> un problema: non modifica le quantità ricevute, non
 * cambia lo stato di adempimento dell'ordine e non sospende nulla. È una scelta di modello, non una
 * semplificazione: tenere separati "cosa è arrivato" e "cosa è andato storto" permette di chiudere
 * una contestazione senza riscrivere la storia delle consegne, e lascia spazio ai resi come
 * operazioni proprie quando serviranno.</p>
 *
 * <p>Consegna e riga di consegna indicate dal client devono appartenere allo stesso ordine: la
 * verifica passa da {@link DeliveryService}, che conosce le consegne, e non dalle foreign key, che
 * non possono esprimere la coincidenza dell'ordine.</p>
 */
@Service
public class IncidentService {

    private final IncidentRepository incidentRepository;
    private final PurchaseOrderService purchaseOrderService;
    private final DeliveryService deliveryService;
    private final IncidentMapper mapper;
    private final Clock clock;

    public IncidentService(IncidentRepository incidentRepository,
                           PurchaseOrderService purchaseOrderService,
                           DeliveryService deliveryService,
                           IncidentMapper mapper,
                           Clock clock) {
        this.incidentRepository = incidentRepository;
        this.purchaseOrderService = purchaseOrderService;
        this.deliveryService = deliveryService;
        this.mapper = mapper;
        this.clock = clock;
    }

    /**
     * Apre una contestazione su un ordine, eventualmente collegata a una consegna o a una riga.
     *
     * <p>L'ordine si legge dal caso d'uso pubblico del modulo ordini: l'ambito dell'attore è
     * applicato lì, quindi un ordine altrui produce un 404 come se non esistesse. Consegna e riga
     * vengono verificate sullo <strong>stesso</strong> ordine; se sono indicate entrambe, la riga
     * deve appartenere a quella consegna, altrimenti la contestazione racconterebbe un fatto che non
     * può essere successo.</p>
     *
     * @param orderId ordine contestato
     * @param request tipo, descrizione e riferimenti facoltativi
     * @param actor utente che apre la contestazione
     * @return la contestazione appena aperta
     * @throws ResourceNotFoundException se l'ordine, la consegna o la riga non esistono o sono fuori
     *     ambito
     * @throws InvalidRequestException se la riga non appartiene alla consegna indicata
     */
    @Transactional
    public IncidentDetailResponse create(UUID orderId, CreateIncidentRequest request,
                                         CurrentActor actor) {
        PurchaseOrder order = purchaseOrderService.requireForActor(orderId, actor);
        Delivery delivery = request.deliveryId() == null ? null
                : deliveryService.requireOfOrder(orderId, request.deliveryId(), actor);
        DeliveryLine deliveryLine = request.deliveryLineId() == null ? null
                : deliveryService.requireLineOfOrder(orderId, request.deliveryLineId(), actor);
        if (delivery != null && deliveryLine != null
                && !deliveryLine.getDelivery().getId().equals(delivery.getId())) {
            throw new InvalidRequestException("deliveryLineId",
                    "La riga di consegna non appartiene alla consegna indicata");
        }

        Incident incident = new Incident(order, delivery, deliveryLine,
                IncidentType.parse(request.type()), request.description().trim(), actor.id(),
                Instant.now(clock));
        return mapper.toDetail(incidentRepository.save(incident));
    }

    /**
     * Elenco paginato di tutte le contestazioni visibili, con filtri facoltativi.
     *
     * @param pageable paginazione e ordinamento già validati
     * @param orderId restringe a un ordine, oppure {@code null}
     * @param status restringe a uno stato, oppure {@code null}
     * @param type restringe a un tipo, oppure {@code null}
     * @param actor utente autenticato, per l'ambito
     */
    @Transactional(readOnly = true)
    public PageResponse<IncidentSummaryResponse> list(Pageable pageable, UUID orderId,
                                                      IncidentStatus status, IncidentType type,
                                                      CurrentActor actor) {
        return PageResponse.of(incidentRepository
                .search(orderId, status, type, RecordScope.ownerId(actor), pageable)
                .map(mapper::toSummary));
    }

    /** Contestazioni di un ordine, dalla più recente; l'ordine deve stare nell'ambito dell'attore. */
    @Transactional(readOnly = true)
    public List<IncidentSummaryResponse> listOfOrder(UUID orderId, CurrentActor actor) {
        purchaseOrderService.requireForActor(orderId, actor);
        return incidentRepository
                .findByOrderForActor(orderId, RecordScope.ownerId(actor))
                .stream()
                .map(mapper::toSummary)
                .toList();
    }

    /** Dettaglio di una contestazione, nei limiti dell'ambito dell'ordine. */
    @Transactional(readOnly = true)
    public IncidentDetailResponse get(UUID incidentId, CurrentActor actor) {
        return mapper.toDetail(requireForActor(incidentId, actor));
    }

    /**
     * Chiude la contestazione dichiarandola risolta, con una nota obbligatoria.
     *
     * @param incidentId contestazione da chiudere
     * @param request nota di chiusura
     * @param actor utente che chiude
     * @throws com.supplierops.common.error.ResolutionNoteRequiredException se la nota manca
     * @throws com.supplierops.common.error.InvalidStateTransitionException se non è aperta
     */
    @Transactional
    public IncidentDetailResponse resolve(UUID incidentId, IncidentResolutionRequest request,
                                          CurrentActor actor) {
        Incident incident = requireForActor(incidentId, actor);
        incident.resolve(requireNote(request.note(), incidentId), actor.id(), Instant.now(clock));
        return mapper.toDetail(incident);
    }

    /**
     * Chiude la contestazione dichiarandola respinta, con una nota obbligatoria.
     *
     * @param incidentId contestazione da chiudere
     * @param request nota di chiusura
     * @param actor utente che chiude
     * @throws com.supplierops.common.error.ResolutionNoteRequiredException se la nota manca
     * @throws com.supplierops.common.error.InvalidStateTransitionException se non è aperta
     */
    @Transactional
    public IncidentDetailResponse reject(UUID incidentId, IncidentResolutionRequest request,
                                         CurrentActor actor) {
        Incident incident = requireForActor(incidentId, actor);
        incident.reject(requireNote(request.note(), incidentId), actor.id(), Instant.now(clock));
        return mapper.toDetail(incident);
    }

    /**
     * Contestazione per identificativo, nei limiti dell'ambito dell'attore.
     *
     * <p>Fuori ambito la risposta è la stessa di un identificativo inesistente: un buyer non deve
     * poter capire se una contestazione esiste.</p>
     */
    private Incident requireForActor(UUID incidentId, CurrentActor actor) {
        return incidentRepository.findForActor(incidentId, RecordScope.ownerId(actor))
                .orElseThrow(() -> new ResourceNotFoundException("Incidente non trovato"));
    }

    /** La nota di chiusura è obbligatoria: vuota o di soli spazi vale come assente. */
    private static String requireNote(String note, UUID incidentId) {
        if (note == null || note.isBlank()) {
            throw new ResolutionNoteRequiredException(incidentId.toString());
        }
        return note.trim();
    }
}
