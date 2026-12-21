package com.supplierops.rfq.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.catalog.domain.Product;
import com.supplierops.catalog.service.ProductService;
import com.supplierops.common.error.DuplicateRfqInvitedSupplierException;
import com.supplierops.common.error.DuplicateRfqLineException;
import com.supplierops.common.error.InactiveSupplierException;
import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.common.error.RfqNotSendableException;
import com.supplierops.common.number.BusinessNumber;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.common.search.SearchTerm;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.common.security.RecordScope;
import com.supplierops.common.time.BusinessClock;
import com.supplierops.rfq.domain.Rfq;
import com.supplierops.rfq.domain.RfqInvitedSupplier;
import com.supplierops.rfq.domain.RfqInvitedSupplierId;
import com.supplierops.rfq.domain.RfqLine;
import com.supplierops.rfq.domain.RfqStatus;
import com.supplierops.rfq.dto.CreateRfqRequest;
import com.supplierops.rfq.dto.ReplaceRfqLinesRequest;
import com.supplierops.rfq.dto.ReplaceRfqSuppliersRequest;
import com.supplierops.rfq.dto.RfqDetailResponse;
import com.supplierops.rfq.dto.RfqLineRequest;
import com.supplierops.rfq.dto.RfqResponse;
import com.supplierops.rfq.dto.UpdateRfqRequest;
import com.supplierops.rfq.repository.RfqInvitedSupplierRepository;
import com.supplierops.rfq.repository.RfqLineRepository;
import com.supplierops.rfq.repository.RfqRepository;
import com.supplierops.supplier.domain.Supplier;
import com.supplierops.supplier.service.SupplierService;

/**
 * Casi d'uso sulle richieste di offerta: creazione in bozza, composizione, invio, chiusura e
 * annullamento.
 *
 * <p>Il service è il punto in cui vivono le regole e i confini transazionali:</p>
 * <ul>
 *   <li>creazione atomica di documento, righe e destinatari nella stessa transazione;</li>
 *   <li>ambito dei record applicato <strong>nella query</strong>: un buyer riceve un 404 sia per
 *       una richiesta di un altro utente sia per un identificativo inesistente, quindi non può
 *       scoprire cosa esiste fuori dal suo ambito;</li>
 *   <li>precondizioni dell'invio (righe, destinatari attivi, scadenza) verificate prima di
 *       cambiare stato;</li>
 *   <li>nessuna modifica fuori dalla bozza: righe, destinatari e scadenza sono congelati dopo
 *       l'invio.</li>
 * </ul>
 *
 * <p>Prodotti e fornitori si leggono dai rispettivi service, non dai loro repository: i moduli
 * comunicano attraverso i casi d'uso pubblici. Un prodotto o un fornitore inesistente produce il
 * 404 di quel modulo e, essendo la transazione unica, non resta nulla a metà.</p>
 *
 * <p>Non esiste alcun processo pianificato: superata la scadenza la richiesta resta nello stato in
 * cui si trova e la chiusura è un'azione esplicita.</p>
 */
@Service
public class RfqService {

    private final RfqRepository rfqRepository;
    private final RfqLineRepository lineRepository;
    private final RfqInvitedSupplierRepository invitedSupplierRepository;
    private final ProductService productService;
    private final SupplierService supplierService;
    private final RfqMapper mapper;
    private final Clock clock;
    private final BusinessClock businessClock;

    public RfqService(RfqRepository rfqRepository,
                      RfqLineRepository lineRepository,
                      RfqInvitedSupplierRepository invitedSupplierRepository,
                      ProductService productService,
                      SupplierService supplierService,
                      RfqMapper mapper,
                      Clock clock,
                      BusinessClock businessClock) {
        this.rfqRepository = rfqRepository;
        this.lineRepository = lineRepository;
        this.invitedSupplierRepository = invitedSupplierRepository;
        this.productService = productService;
        this.supplierService = supplierService;
        this.mapper = mapper;
        this.clock = clock;
        this.businessClock = businessClock;
    }

    /**
     * Crea una bozza con righe e destinatari in un'unica transazione.
     *
     * <p>Il numero leggibile arriva dalla sequence e l'anno dall'orologio dell'applicazione: il
     * documento nasce già identificabile a voce. Un rollback consuma il progressivo, quindi la
     * sequenza può presentare buchi.</p>
     */
    @Transactional
    public RfqDetailResponse create(CreateRfqRequest request, CurrentActor actor) {
        Map<UUID, Product> products = resolveProducts(request.lines());
        List<Supplier> suppliers = resolveSuppliers(request.suppliers());
        Instant now = Instant.now(clock);

        String number = BusinessNumber.format("RFQ", businessClock.currentYear(),
                rfqRepository.nextNumber());
        Rfq rfq = new Rfq(number, request.title().trim(), request.dueDate());
        rfq.changeDescription(textOrNull(request.description()));
        // L'elenco degli invitati non ha un'associazione verso la richiesta di offerta, quindi
        // Hibernate non può dedurre l'ordine degli insert: la riga del documento viene scritta
        // subito, così la foreign key la trova sempre.
        rfqRepository.saveAndFlush(rfq);

        saveLines(rfq, request.lines(), products);
        saveInvitations(rfq.getId(), suppliers, now);
        return detail(rfq);
    }

    /**
     * Elenco paginato: {@code q} cerca su numero e titolo, {@code status} filtra lo stato e
     * l'ambito dell'attore restringe la query.
     */
    @Transactional(readOnly = true)
    public PageResponse<RfqResponse> list(Pageable pageable, String q, RfqStatus status,
                                          CurrentActor actor) {
        return PageResponse.of(rfqRepository
                .search(SearchTerm.like(q), status, ownerScope(actor), pageable)
                .map(mapper::toResponse));
    }

    @Transactional(readOnly = true)
    public RfqDetailResponse get(UUID rfqId, CurrentActor actor) {
        return detail(requireForActor(rfqId, actor));
    }

    /** Sostituisce l'intestazione della bozza; fuori dalla bozza la modifica è rifiutata. */
    @Transactional
    public RfqDetailResponse update(UUID rfqId, UpdateRfqRequest request, CurrentActor actor) {
        Rfq rfq = requireForActor(rfqId, actor);
        rfq.changeTitle(request.title().trim());
        rfq.changeDescription(textOrNull(request.description()));
        rfq.changeDueDate(request.dueDate());
        return detail(rfq);
    }

    /**
     * Sostituisce tutte le righe della bozza.
     *
     * <p>Le righe nuove vengono costruite <strong>prima</strong> della cancellazione: se un
     * prodotto non esiste la risposta è 404 e il documento resta com'era, senza righe perse.</p>
     */
    @Transactional
    public RfqDetailResponse replaceLines(UUID rfqId, ReplaceRfqLinesRequest request,
                                          CurrentActor actor) {
        Rfq rfq = requireForActor(rfqId, actor);
        rfq.requireEditable();
        Map<UUID, Product> products = resolveProducts(request.lines());

        lineRepository.deleteByRfqId(rfqId);
        saveLines(rfq, request.lines(), products);
        return detail(rfq);
    }

    /**
     * Sostituisce tutti i fornitori invitati della bozza.
     *
     * <p>I fornitori devono esistere; la verifica di attività avviene all'invio, perché un
     * fornitore può essere riattivato nel frattempo. Nessun controllo sull'identificativo sconosciuto
     * viene saltato: la lista si costruisce prima di toccare quella esistente.</p>
     */
    @Transactional
    public RfqDetailResponse replaceSuppliers(UUID rfqId, ReplaceRfqSuppliersRequest request,
                                              CurrentActor actor) {
        Rfq rfq = requireForActor(rfqId, actor);
        rfq.requireEditable();
        List<Supplier> suppliers = resolveSuppliers(request.suppliers());

        invitedSupplierRepository.deleteByRfqId(rfqId);
        saveInvitations(rfqId, suppliers, Instant.now(clock));
        return detail(rfq);
    }

    /**
     * Invia la richiesta ai fornitori invitati.
     *
     * <p>Ordine dei controlli: prima lo stato (una richiesta già inviata non torna in bozza), poi
     * il contenuto — almeno una riga, almeno un destinatario, tutti attivi — e infine la scadenza,
     * che il documento verifica da sé. La transazione unica garantisce che un rifiuto non lasci
     * tracce.</p>
     */
    @Transactional
    public RfqDetailResponse send(UUID rfqId, CurrentActor actor) {
        Rfq rfq = requireForActor(rfqId, actor);
        rfq.requireTransitionTo(RfqStatus.SENT);

        if (lineRepository.findDetailedByRfqId(rfqId).isEmpty()) {
            throw new RfqNotSendableException(
                    "La richiesta di offerta " + rfq.getNumber() + " non ha righe");
        }
        List<RfqInvitedSupplier> invited = invitedSupplierRepository.findDetailedByRfqId(rfqId);
        if (invited.isEmpty()) {
            throw new RfqNotSendableException("La richiesta di offerta " + rfq.getNumber()
                    + " non ha fornitori invitati");
        }
        for (RfqInvitedSupplier invitation : invited) {
            if (!invitation.getSupplier().isActive()) {
                throw new InactiveSupplierException(invitation.getSupplier().getName());
            }
        }

        rfq.send(businessClock.today(), Instant.now(clock));
        return detail(rfq);
    }

    /** Chiude la raccolta delle risposte: ammesso solo da inviata. */
    @Transactional
    public RfqDetailResponse close(UUID rfqId, CurrentActor actor) {
        Rfq rfq = requireForActor(rfqId, actor);
        rfq.close(Instant.now(clock));
        return detail(rfq);
    }

    /** Annulla la richiesta da bozza, inviata o chiusa; annullata e aggiudicata sono terminali. */
    @Transactional
    public RfqDetailResponse cancel(UUID rfqId, CurrentActor actor) {
        Rfq rfq = requireForActor(rfqId, actor);
        rfq.cancel(Instant.now(clock));
        return detail(rfq);
    }

    /**
     * Documento per identificativo, nei limiti dell'ambito dell'attore.
     *
     * <p>Un identificativo di un altro utente produce lo stesso 404 di un identificativo
     * inesistente: rispondere 403 direbbe che il record esiste.</p>
     *
     * <p>È pubblico perché è il modo con cui gli altri moduli (le offerte, e in seguito gli ordini)
     * accedono al documento: un modulo non usa i repository di un altro, passa dai suoi casi d'uso.
     * L'entità resta gestita nella stessa transazione, quindi le modifiche fatte dal chiamante
     * vengono salvate insieme alle sue.</p>
     */
    public Rfq requireForActor(UUID rfqId, CurrentActor actor) {
        return rfqRepository.findForActor(rfqId, RecordScope.ownerId(actor))
                .orElseThrow(() -> new ResourceNotFoundException("Richiesta di offerta non trovata"));
    }

    /** Righe della richiesta con il prodotto già caricato: base del confronto delle offerte. */
    @Transactional(readOnly = true)
    public List<RfqLine> linesOf(UUID rfqId) {
        return lineRepository.findDetailedByRfqId(rfqId);
    }

    /**
     * Richiesta per numero leggibile.
     *
     * <p>È il modo con cui l'endpoint di intake identifica la richiesta: il documento commerciale
     * porta il numero che il fornitore ha letto, non un identificativo interno. Non applica ambito
     * perché l'intake non agisce per conto di una persona: la chiave API non ha un proprietario.
     * L'entità resta gestita nella transazione del chiamante.</p>
     */
    @Transactional(readOnly = true)
    public Optional<Rfq> findByNumber(String number) {
        return rfqRepository.findByNumber(number);
    }

    /**
     * Riga per identificativo, senza vincolo di ambito: serve al chiamante per distinguere una riga
     * inesistente da una riga di un'altra richiesta di offerta.
     */
    @Transactional(readOnly = true)
    public Optional<RfqLine> findLine(UUID lineId) {
        return lineRepository.findById(lineId);
    }

    /** Dice se il fornitore è fra i destinatari della richiesta: solo chi è invitato può rispondere. */
    @Transactional(readOnly = true)
    public boolean isInvited(UUID rfqId, UUID supplierId) {
        return invitedSupplierRepository.existsById(new RfqInvitedSupplierId(rfqId, supplierId));
    }

    /** Dettaglio del documento, per chi deve restituirlo dopo averlo modificato. */
    @Transactional(readOnly = true)
    public RfqDetailResponse detailOf(Rfq rfq) {
        return detail(rfq);
    }

    /**
     * Filtro di ambito da passare alla query: {@code null} significa "tutte".
     *
     * <p>La regola è condivisa con gli altri moduli transazionali e vive in
     * {@link RecordScope}.</p>
     */
    private static UUID ownerScope(CurrentActor actor) {
        return RecordScope.ownerId(actor);
    }

    /** Dettaglio con righe e destinatari: due query mirate, nessun caricamento per riga. */
    private RfqDetailResponse detail(Rfq rfq) {
        return mapper.toDetail(rfq,
                lineRepository.findDetailedByRfqId(rfq.getId()),
                invitedSupplierRepository.findDetailedByRfqId(rfq.getId()));
    }

    private void saveLines(Rfq rfq, List<RfqLineRequest> requests, Map<UUID, Product> products) {
        List<RfqLine> lines = new ArrayList<>();
        for (RfqLineRequest request : requests) {
            RfqLine line = new RfqLine(rfq, products.get(request.productId()), request.quantity());
            line.changeNote(textOrNull(request.note()));
            lines.add(line);
        }
        lineRepository.saveAll(lines);
    }

    private void saveInvitations(UUID rfqId, List<Supplier> suppliers, Instant invitedAt) {
        List<RfqInvitedSupplier> invitations = new ArrayList<>();
        for (Supplier supplier : suppliers) {
            invitations.add(new RfqInvitedSupplier(rfqId, supplier, invitedAt));
        }
        invitedSupplierRepository.saveAll(invitations);
    }

    /**
     * Risolve i prodotti delle righe, rifiutando quelli ripetuti.
     *
     * <p>La mappa conserva l'ordine di richiesta e dà accesso al prodotto già caricato: il
     * duplicato si riconosce senza una seconda query e senza aspettare la violazione del vincolo
     * unico del database, che resta comunque l'ultima difesa.</p>
     */
    private Map<UUID, Product> resolveProducts(List<RfqLineRequest> requests) {
        Map<UUID, Product> products = new LinkedHashMap<>();
        for (RfqLineRequest request : requests) {
            if (request == null) {
                throw new InvalidRequestException("lines", "Riga mancante nell'elenco");
            }
            UUID productId = request.productId();
            if (products.containsKey(productId)) {
                throw new DuplicateRfqLineException(products.get(productId).getSku());
            }
            products.put(productId, productService.getById(productId));
        }
        return products;
    }

    /**
     * Risolve i fornitori invitati, rifiutando quelli ripetuti.
     *
     * <p>Un fornitore disattivato è ammesso in bozza: potrebbe essere riattivato prima
     * dell'invio, ed è l'invio a richiedere che tutti i destinatari siano attivi.</p>
     */
    private List<Supplier> resolveSuppliers(List<UUID> supplierIds) {
        if (supplierIds == null || supplierIds.isEmpty()) {
            return List.of();
        }
        Map<UUID, Supplier> suppliers = new LinkedHashMap<>();
        for (UUID supplierId : supplierIds) {
            if (supplierId == null) {
                throw new InvalidRequestException("suppliers",
                        "Identificativo del fornitore mancante");
            }
            if (suppliers.containsKey(supplierId)) {
                throw new DuplicateRfqInvitedSupplierException(suppliers.get(supplierId).getName());
            }
            suppliers.put(supplierId, supplierService.getById(supplierId));
        }
        return List.copyOf(suppliers.values());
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
