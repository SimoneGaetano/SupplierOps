package com.supplierops.order.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.OrderAlreadyExistsException;
import com.supplierops.common.error.OrderHasDeliveriesException;
import com.supplierops.common.error.OrderNotSubmittableException;
import com.supplierops.common.error.OrderTotalsMismatchException;
import com.supplierops.common.error.OfferNotSelectedException;
import com.supplierops.common.error.RejectionReasonRequiredException;
import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.common.money.MoneyAmounts;
import com.supplierops.common.number.BusinessNumber;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.common.search.SearchTerm;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.common.security.RecordScope;
import com.supplierops.common.time.BusinessClock;
import com.supplierops.offer.domain.Offer;
import com.supplierops.offer.domain.OfferLine;
import com.supplierops.offer.domain.OfferStatus;
import com.supplierops.offer.service.OfferService;
import com.supplierops.order.domain.OrderStatus;
import com.supplierops.order.domain.PurchaseOrder;
import com.supplierops.order.domain.PurchaseOrderLine;
import com.supplierops.order.dto.CreateOrderRequest;
import com.supplierops.order.dto.OrderDetailResponse;
import com.supplierops.order.dto.OrderSummaryResponse;
import com.supplierops.order.repository.PurchaseOrderLineRepository;
import com.supplierops.order.repository.PurchaseOrderRepository;
import com.supplierops.rfq.domain.RfqLine;

/**
 * Casi d'uso sugli ordini d'acquisto: creazione da un'offerta selezionata, invio in approvazione,
 * approvazione, rifiuto e annullamento.
 *
 * <p>Tre regole governano il modulo:</p>
 * <ul>
 *   <li>l'ordine nasce solo da un'offerta <strong>selezionata</strong> e ne copia i valori
 *       commerciali: descrizione, unità e prezzo diventano uno snapshot e non si rileggono più.
 *       La quantità ordinata viene dalla riga della richiesta di offerta, che è la base
 *       quantitativa comune a tutte le offerte;</li>
 *   <li>i totali sono <strong>memorizzati</strong> ma ricalcolati prima di ogni passaggio
 *       irreversibile: un totale che non torna sulle righe ferma l'operazione invece di approvare un
 *       importo sbagliato;</li>
 *   <li>l'approvazione è un atto di supervisione: il ruolo è imposto dalle regole di sicurezza,
 *       mentre il divieto di approvare il proprio ordine richiede {@code created_by} e vive quindi
 *       nel documento, dove quella informazione esiste.</li>
 * </ul>
 *
 * <p>Offerta e righe si leggono dai casi d'uso pubblici di {@link OfferService}: un modulo non usa i
 * repository di un altro. L'ambito "record propri" del buyer è applicato nella query, quindi un
 * ordine o un'offerta fuori ambito produce lo stesso 404 di un identificativo inesistente.</p>
 */
@Service
public class PurchaseOrderService {

    private final PurchaseOrderRepository orderRepository;
    private final PurchaseOrderLineRepository lineRepository;
    private final OfferService offerService;
    private final DeliveryLookup deliveryLookup;
    private final OrderMapper mapper;
    private final Clock clock;
    private final BusinessClock businessClock;

    public PurchaseOrderService(PurchaseOrderRepository orderRepository,
                                PurchaseOrderLineRepository lineRepository,
                                OfferService offerService,
                                DeliveryLookup deliveryLookup,
                                OrderMapper mapper,
                                Clock clock,
                                BusinessClock businessClock) {
        this.orderRepository = orderRepository;
        this.lineRepository = lineRepository;
        this.offerService = offerService;
        this.deliveryLookup = deliveryLookup;
        this.mapper = mapper;
        this.clock = clock;
        this.businessClock = businessClock;
    }

    /**
     * Crea una bozza d'ordine da un'offerta selezionata.
     *
     * <p>Il numero leggibile arriva dalla sequence e l'anno dall'orologio dell'applicazione. Le righe
     * sono una per ogni riga dell'offerta e portano lo snapshot dei valori commerciali: da qui in poi
     * modificare il catalogo o l'offerta non cambia ciò che è stato ordinato. Un rollback consuma il
     * progressivo, quindi la sequenza può presentare buchi.</p>
     */
    @Transactional
    public OrderDetailResponse create(CreateOrderRequest request, CurrentActor actor) {
        Offer offer = offerService.requireForActor(request.offerId(), actor);
        if (offer.getStatus() != OfferStatus.SELECTED) {
            throw new OfferNotSelectedException(offer.getRfq().getNumber(),
                    offer.getStatus().name());
        }
        if (orderRepository.existsByOfferId(offer.getId())) {
            throw new OrderAlreadyExistsException(offer.getRfq().getNumber());
        }

        List<OfferLine> offerLines = offerService.linesOf(offer.getId());
        List<BigDecimal> lineTotals = offerLines.stream()
                .map(line -> MoneyAmounts.lineTotal(line.getUnitPrice(),
                        line.getRfqLine().getQuantityRequested()))
                .toList();
        BigDecimal subtotal = MoneyAmounts.documentTotal(lineTotals);

        String number = BusinessNumber.format("PO", businessClock.currentYear(),
                orderRepository.nextNumber());
        PurchaseOrder order = new PurchaseOrder(number, offer, offer.getRfq(), offer.getSupplier(),
                offer.getCurrency(), subtotal);
        // Le righe hanno una foreign key verso l'ordine: il documento viene scritto subito, così
        // l'insert delle righe la trova sempre.
        orderRepository.saveAndFlush(order);

        List<PurchaseOrderLine> lines = new ArrayList<>();
        for (int index = 0; index < offerLines.size(); index++) {
            OfferLine offerLine = offerLines.get(index);
            RfqLine rfqLine = offerLine.getRfqLine();
            lines.add(new PurchaseOrderLine(order, offerLine, rfqLine.getProduct(),
                    rfqLine.getProduct().getName(), rfqLine.getProduct().getUnitOfMeasure(),
                    offerLine.getUnitPrice(), offerLine.getLeadTimeDays(),
                    rfqLine.getQuantityRequested(), lineTotals.get(index)));
        }
        lineRepository.saveAll(lines);
        return detail(order);
    }

    /**
     * Elenco paginato: {@code q} cerca su numero e nome del fornitore, {@code status} filtra lo
     * stato di approvazione e l'ambito dell'attore restringe la query.
     */
    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> list(Pageable pageable, String q, OrderStatus status,
                                                   CurrentActor actor) {
        return PageResponse.of(orderRepository
                .search(SearchTerm.like(q), status, RecordScope.ownerId(actor), pageable)
                .map(mapper::toSummary));
    }

    /** Dettaglio con le righe; l'ordine deve stare nel proprio ambito. */
    @Transactional(readOnly = true)
    public OrderDetailResponse get(UUID orderId, CurrentActor actor) {
        return detail(requireForActor(orderId, actor));
    }

    /**
     * Sottopone l'ordine ad approvazione.
     *
     * <p>Prima di cambiare stato verifica che ci sia qualcosa da approvare — almeno una riga — e che
     * i totali memorizzati corrispondano ancora alle righe. Un ordine senza righe o con totali
     * incoerenti non deve arrivare a un approvatore.</p>
     */
    @Transactional
    public OrderDetailResponse submit(UUID orderId, CurrentActor actor) {
        PurchaseOrder order = requireForActor(orderId, actor);
        order.requireTransitionTo(OrderStatus.PENDING_APPROVAL);

        List<PurchaseOrderLine> lines = lineRepository.findDetailedByOrderId(orderId);
        if (lines.isEmpty()) {
            throw new OrderNotSubmittableException(order.getNumber(), "l'ordine non ha righe");
        }
        requireCoherentTotals(order, lines);
        order.submit(Instant.now(clock));
        return detail(order);
    }

    /**
     * Approva l'ordine in attesa.
     *
     * <p>I totali vengono riverificati un'ultima volta: fra l'invio in approvazione e questo momento
     * il documento potrebbe essere stato alterato, e un'approvazione è definitiva. Il divieto di
     * approvare il proprio ordine è nel documento, perché richiede di conoscerne il creatore.</p>
     */
    @Transactional
    public OrderDetailResponse approve(UUID orderId, CurrentActor actor) {
        PurchaseOrder order = requireForActor(orderId, actor);
        order.requireTransitionTo(OrderStatus.APPROVED);
        requireCoherentTotals(order, lineRepository.findDetailedByOrderId(orderId));
        order.approve(actor.id(), Instant.now(clock));
        return detail(order);
    }

    /** Rifiuta l'ordine in attesa con una motivazione obbligatoria. */
    @Transactional
    public OrderDetailResponse reject(UUID orderId, String reason, CurrentActor actor) {
        PurchaseOrder order = requireForActor(orderId, actor);
        order.requireTransitionTo(OrderStatus.REJECTED);
        order.reject(requireReason(reason, order.getNumber()), Instant.now(clock));
        return detail(order);
    }

    /**
     * Annulla l'ordine da bozza, in attesa o approvato; rifiutato e annullato sono terminali.
     *
     * <p>Un ordine con <strong>consegne registrate</strong> non si annulla: la merce è arrivata, e
     * uno stato "annullato" racconterebbe il contrario. Il controllo passa dal port
     * {@link DeliveryLookup}, perché l'informazione vive nel modulo delle consegne. Lo stato della
     * macchina a stati viene verificato <em>prima</em> della ricerca delle consegne, così un ordine
     * già rifiutato risponde con la transizione non ammessa e non con un conflitto sulle consegne.</p>
     *
     * <p>Un ordine annullato conserva l'istante dell'annullamento e resta leggibile: è la forma di
     * cancellazione prevista per i documenti con uno storico.</p>
     *
     * @throws com.supplierops.common.error.OrderHasDeliveriesException se esistono consegne
     */
    @Transactional
    public OrderDetailResponse cancel(UUID orderId, CurrentActor actor) {
        PurchaseOrder order = requireForActor(orderId, actor);
        order.requireTransitionTo(OrderStatus.CANCELLED);
        if (deliveryLookup.hasDeliveries(orderId)) {
            throw new OrderHasDeliveriesException(order.getNumber());
        }
        order.cancel(Instant.now(clock));
        return detail(order);
    }

    /**
     * Ordine per identificativo, nei limiti dell'ambito dell'attore.
     *
     * <p>È anche il caso d'uso che gli altri moduli usano per leggere un ordine: consegne e
     * incidenti non conoscono il repository degli ordini, passano da qui. Fuori ambito la risposta è
     * la stessa di un identificativo inesistente, quindi un buyer non può scoprire cosa esiste fuori
     * dal suo perimetro.</p>
     *
     * @param orderId ordine richiesto
     * @param actor utente autenticato
     * @return l'ordine come entità gestita, modificabile nella stessa transazione
     * @throws com.supplierops.common.error.ResourceNotFoundException se non esiste o è fuori ambito
     */
    @Transactional(readOnly = true)
    public PurchaseOrder requireForActor(UUID orderId, CurrentActor actor) {
        return orderRepository.findForActor(orderId, RecordScope.ownerId(actor))
                .orElseThrow(() -> new ResourceNotFoundException("Ordine non trovato"));
    }

    /**
     * Apre la registrazione di una consegna: blocca l'ordine e verifica che sia consegnabile.
     *
     * <p>Il lock pessimistico è la difesa contro due consegne simultanee sullo stesso ordine: la
     * seconda transazione attende il commit della prima e legge le quantità già aggiornate, quindi
     * il limite cumulato non viene superato due volte. Il controllo sullo stato vive nel documento
     * ({@link PurchaseOrder#requireDeliverable()}), il lock nella query.</p>
     *
     * <p>Va chiamato dentro la transazione che registra la consegna: il lock dura fino al suo
     * termine, e solo allora le quantità diventano visibili agli altri.</p>
     *
     * @param orderId ordine su cui registrare la consegna
     * @param actor utente autenticato
     * @return l'ordine bloccato, come entità gestita
     * @throws com.supplierops.common.error.ResourceNotFoundException se non esiste o è fuori ambito
     * @throws com.supplierops.common.error.OrderNotDeliverableException se non è approvato
     */
    @Transactional
    public PurchaseOrder beginDelivery(UUID orderId, CurrentActor actor) {
        PurchaseOrder order = orderRepository.lockForActor(orderId, RecordScope.ownerId(actor))
                .orElseThrow(() -> new ResourceNotFoundException("Ordine non trovato"));
        order.requireDeliverable();
        return order;
    }

    /**
     * Righe dell'ordine come entità gestite, lette <strong>dopo</strong> il lock.
     *
     * <p>L'ordine delle operazioni conta: leggere le righe prima del lock significherebbe basare il
     * calcolo delle quantità su uno stato che un'altra transazione può aver già cambiato.</p>
     *
     * @param orderId ordine di cui servono le righe
     * @return le righe con prodotto e riferimento all'offerta, ordinate per nome del prodotto
     */
    @Transactional(readOnly = true)
    public List<PurchaseOrderLine> linesOf(UUID orderId) {
        return lineRepository.findDetailedByOrderId(orderId);
    }

    /** Dettaglio dell'ordine con le righe ordinate nel database. */
    private OrderDetailResponse detail(PurchaseOrder order) {
        return mapper.toDetail(order, lineRepository.findDetailedByOrderId(order.getId()));
    }

    /**
     * Riverifica i totali memorizzati sulle righe.
     *
     * <p>Ogni riga deve valere prezzo per quantità arrotondato, e la somma delle righe deve
     * coincidere con subtotale e totale. Un'eventuale differenza non si corregge in silenzio: il
     * documento non è affidabile e l'operazione si ferma.</p>
     */
    private static void requireCoherentTotals(PurchaseOrder order, List<PurchaseOrderLine> lines) {
        List<BigDecimal> recomputed = lines.stream()
                .map(line -> MoneyAmounts.lineTotal(line.getUnitPriceSnapshot(),
                        line.getQuantityOrdered()))
                .toList();
        boolean linesMatch = true;
        for (int index = 0; index < lines.size(); index++) {
            if (recomputed.get(index).compareTo(lines.get(index).getLineTotal()) != 0) {
                linesMatch = false;
                break;
            }
        }
        BigDecimal total = MoneyAmounts.documentTotal(recomputed);
        if (!linesMatch
                || order.getSubtotal().compareTo(total) != 0
                || order.getTotalAmount().compareTo(total) != 0) {
            throw new OrderTotalsMismatchException(order.getNumber());
        }
    }

    /** La motivazione del rifiuto è obbligatoria: vuota o di soli spazi vale come assente. */
    private static String requireReason(String reason, String orderNumber) {
        if (reason == null || reason.isBlank()) {
            throw new RejectionReasonRequiredException(orderNumber);
        }
        return reason.trim();
    }
}
