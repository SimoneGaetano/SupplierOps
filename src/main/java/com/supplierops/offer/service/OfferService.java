package com.supplierops.offer.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.DuplicateOfferLineException;
import com.supplierops.common.error.InactiveSupplierException;
import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.common.error.InvalidStateTransitionException;
import com.supplierops.common.error.OfferAlreadyExistsException;
import com.supplierops.common.error.OfferIncompleteException;
import com.supplierops.common.error.ResourceNotFoundException;
import com.supplierops.common.error.RfqNotAcceptingOffersException;
import com.supplierops.common.error.SupplierNotInvitedException;
import com.supplierops.common.money.MoneyAmounts;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.common.security.RecordScope;
import com.supplierops.common.time.BusinessClock;
import com.supplierops.offer.domain.Offer;
import com.supplierops.offer.domain.OfferLine;
import com.supplierops.offer.domain.OfferStatus;
import com.supplierops.offer.dto.CreateOfferRequest;
import com.supplierops.offer.dto.OfferComparisonResponse;
import com.supplierops.offer.dto.OfferDetailResponse;
import com.supplierops.offer.dto.OfferIntakeSnapshot;
import com.supplierops.offer.dto.OfferLineRequest;
import com.supplierops.offer.dto.OfferSummaryResponse;
import com.supplierops.offer.dto.ReplaceOfferLinesRequest;
import com.supplierops.offer.dto.UpdateOfferRequest;
import com.supplierops.offer.repository.OfferLineRepository;
import com.supplierops.offer.repository.OfferRepository;
import com.supplierops.rfq.domain.Rfq;
import com.supplierops.rfq.domain.RfqLine;
import com.supplierops.rfq.domain.RfqStatus;
import com.supplierops.rfq.dto.RfqDetailResponse;
import com.supplierops.rfq.service.RfqService;
import com.supplierops.supplier.domain.Supplier;
import com.supplierops.supplier.service.SupplierService;

/**
 * Casi d'uso sulle offerte: registrazione per conto del fornitore, composizione, presentazione,
 * ritiro, confronto e selezione della vincitrice.
 *
 * <p>Tre regole governano tutto il modulo:</p>
 * <ul>
 *   <li>l'offerta non è mai parziale in ciò che dichiara: prezzi e tempi stanno nelle righe, mentre
 *       quantità, valuta e totali sono della richiesta o calcolati dal server;</li>
 *   <li>le due scadenze hanno effetti diversi: una richiesta scaduta non accetta più offerte ma non
 *       impedisce di aggiudicare un'offerta ricevuta in tempo; un'offerta scaduta non si presenta e
 *       non si seleziona. Nessuna delle due è uno stato, nessun processo pianificato le applica;</li>
 *   <li>l'ambito dei record è applicato <strong>nella query</strong>: un buyer riceve un 404 sia per
 *       un'offerta inesistente sia per quella di un'altra richiesta.</li>
 * </ul>
 *
 * <p>La selezione è l'unica operazione del modulo che modifica tre record insieme: richiesta,
 * offerta scelta e offerte non scelte. Vive in un solo metodo {@code @Transactional} e, in caso di
 * errore, non lascia nulla a metà.</p>
 *
 * <p>Richiesta di offerta, righe e fornitori si leggono dai casi d'uso di {@link RfqService} e
 * {@link SupplierService}: un modulo non usa i repository di un altro.</p>
 */
@Service
@EnableConfigurationProperties(OfferProperties.class)
public class OfferService {

    /** Stati che partecipano al confronto: le bozze e le offerte ritirate restano fuori. */
    private static final List<OfferStatus> COMPARABLE_STATUSES =
            List.of(OfferStatus.SUBMITTED, OfferStatus.SELECTED, OfferStatus.REJECTED);

    private final OfferRepository offerRepository;
    private final OfferLineRepository offerLineRepository;
    private final RfqService rfqService;
    private final SupplierService supplierService;
    private final OfferMapper mapper;
    private final OfferProperties properties;
    private final Clock clock;
    private final BusinessClock businessClock;

    public OfferService(OfferRepository offerRepository,
                        OfferLineRepository offerLineRepository,
                        RfqService rfqService,
                        SupplierService supplierService,
                        OfferMapper mapper,
                        OfferProperties properties,
                        Clock clock,
                        BusinessClock businessClock) {
        this.offerRepository = offerRepository;
        this.offerLineRepository = offerLineRepository;
        this.rfqService = rfqService;
        this.supplierService = supplierService;
        this.mapper = mapper;
        this.properties = properties;
        this.clock = clock;
        this.businessClock = businessClock;
    }

    /**
     * Registra una bozza di offerta per un fornitore invitato.
     *
     * <p>La valuta la decide il server; il fornitore deve esistere, essere invitato alla richiesta
     * ed essere attivo. La coppia (richiesta, fornitore) è unica: la seconda offerta dello stesso
     * fornitore è un errore, perché renderebbe ambiguo quale sia la sua risposta.</p>
     */
    @Transactional
    public OfferDetailResponse create(UUID rfqId, CreateOfferRequest request, CurrentActor actor) {
        Rfq rfq = rfqService.requireForActor(rfqId, actor);
        requireAcceptsOffers(rfq, businessClock.today());

        Supplier supplier = supplierService.getById(request.supplierId());
        if (!rfqService.isInvited(rfqId, supplier.getId())) {
            throw new SupplierNotInvitedException(supplier.getName(), rfq.getNumber());
        }
        if (!supplier.isActive()) {
            throw new InactiveSupplierException(supplier.getName());
        }
        if (offerRepository.existsByRfqIdAndSupplierId(rfqId, supplier.getId())) {
            throw new OfferAlreadyExistsException(supplier.getName(), rfq.getNumber());
        }

        Offer offer = new Offer(rfq, supplier, currency(request.currency()));
        offer.changeValidity(request.validUntil());
        offer.changeNote(textOrNull(request.note()));
        offerRepository.save(offer);
        return detailOf(offer);
    }

    /**
     * Offerte della richiesta in forma leggera, ordinate per nome del fornitore.
     *
     * <p>Il totale di ogni offerta costa una query sola per tutte le offerte, non una per offerta:
     * le righe si leggono in blocco e si raggruppano in memoria.</p>
     */
    @Transactional(readOnly = true)
    public List<OfferSummaryResponse> list(UUID rfqId, CurrentActor actor) {
        rfqService.requireForActor(rfqId, actor);
        LocalDate today = businessClock.today();
        List<Offer> offers = offerRepository.findByRfqIdWithSupplier(rfqId);
        Map<UUID, BigDecimal> totals = totalsByOffer(offers, linesByOffer(offers));
        return offers.stream()
                .map(offer -> mapper.toSummary(offer, totals.get(offer.getId()), today))
                .toList();
    }

    /** Dettaglio con le righe; l'offerta deve stare in una richiesta nel proprio ambito. */
    @Transactional(readOnly = true)
    public OfferDetailResponse get(UUID offerId, CurrentActor actor) {
        return detailOf(findForActor(offerId, actor));
    }

    /** Aggiorna nota e validità della bozza: è il completamento della registrazione parziale. */
    @Transactional
    public OfferDetailResponse update(UUID offerId, UpdateOfferRequest request, CurrentActor actor) {
        Offer offer = findForActor(offerId, actor);
        offer.changeValidity(request.validUntil());
        offer.changeNote(textOrNull(request.note()));
        return detailOf(offer);
    }

    /**
     * Sostituisce tutte le righe della bozza.
     *
     * <p>Le righe nuove vengono risolte <strong>prima</strong> della cancellazione: una riga
     * inesistente, appartenente a un'altra richiesta o ripetuta produce un errore senza perdere le
     * righe già registrate. La sostituzione è in blocco perché la registrazione di un'offerta è un
     * atto unico, non una sequenza di aggiunte.</p>
     */
    @Transactional
    public OfferDetailResponse replaceLines(UUID offerId, ReplaceOfferLinesRequest request,
                                            CurrentActor actor) {
        Offer offer = findForActor(offerId, actor);
        offer.requireEditable();
        applyLines(offer, request.lines());
        return detailOf(offer);
    }

    /**
     * Registra una bozza a partire dai dati estratti da un documento commerciale.
     *
     * <p>È la stessa registrazione di {@link #create}, con due differenze volute: il chiamante è
     * l'endpoint di intake, che non ha un utente autenticato e quindi non ha un ambito da
     * applicare, e l'offerta nasce con {@code source = INTAKE} e la chiave di idempotenza che l'ha
     * prodotta. Le precondizioni sono le stesse — richiesta che accetta offerte, fornitore invitato
     * e attivo, una sola offerta per coppia richiesta/fornitore — e restano qui: l'intake non
     * riscrive nessuna regola del dominio, si limita a chiamare questo caso d'uso.</p>
     *
     * <p>Righe e validità si applicano nella stessa transazione della creazione: una bozza senza
     * righe o con righe a metà non esiste. Lo stato resta {@code DRAFT}: presentare l'offerta è un
     * atto del buyer con l'endpoint normale.</p>
     *
     * @param rfq richiesta di offerta, già risolta per numero dal chiamante
     * @param supplier fornitore invitato, già risolto per partita IVA dal chiamante
     * @param intakeReference chiave di idempotenza della chiamata di intake
     * @param currency valuta dichiarata dal documento: deve essere quella configurata
     * @param validUntil ultimo giorno di validità dichiarato dal documento
     * @param note nota facoltativa dell'offerta
     * @param lines righe da quotare, una per ogni riga della richiesta
     */
    @Transactional
    public OfferDetailResponse createFromIntake(Rfq rfq, Supplier supplier, String intakeReference,
                                                String currency, LocalDate validUntil, String note,
                                                List<OfferLineRequest> lines) {
        requireAcceptsOffers(rfq, businessClock.today());
        if (!rfqService.isInvited(rfq.getId(), supplier.getId())) {
            throw new SupplierNotInvitedException(supplier.getName(), rfq.getNumber());
        }
        if (!supplier.isActive()) {
            throw new InactiveSupplierException(supplier.getName());
        }
        if (offerRepository.existsByRfqIdAndSupplierId(rfq.getId(), supplier.getId())) {
            throw new OfferAlreadyExistsException(supplier.getName(), rfq.getNumber());
        }

        Offer offer = Offer.fromIntake(rfq, supplier, currency(currency), intakeReference);
        offer.changeValidity(validUntil);
        offer.changeNote(textOrNull(note));
        offerRepository.save(offer);
        applyLines(offer, lines);
        return detailOf(offer);
    }

    /**
     * Offerta creata da una chiave di idempotenza dell'intake, se esiste.
     *
     * <p>È il caso d'uso di lettura che rende possibile l'idempotenza: l'endpoint di intake chiede
     * se quella chiave ha già prodotto un'offerta e, in caso affermativo, confronta il corpo della
     * richiesta con ciò che l'offerta dichiara. L'offerta si legge con le righe, il fornitore e la
     * richiesta: la risposta di un retry deve poter essere costruita senza altre query.</p>
     */
    @Transactional(readOnly = true)
    public Optional<OfferIntakeSnapshot> findIntakeSnapshot(String intakeReference) {
        return offerRepository.findByIntakeReference(intakeReference).map(this::intakeSnapshotOf);
    }

    /**
     * Dice se il fornitore ha già un'offerta per la richiesta.
     *
     * <p>Serve all'intake per elencare fra i problemi ciò che il dominio rifiuterebbe comunque:
     * l'unicità della coppia richiesta/fornitore resta una regola di questo modulo, qui solo
     * interrogabile.</p>
     */
    @Transactional(readOnly = true)
    public boolean existsFor(UUID rfqId, UUID supplierId) {
        return offerRepository.existsByRfqIdAndSupplierId(rfqId, supplierId);
    }

    /**
     * Presenta l'offerta: da qui il fornitore ha dichiarato prezzi, tempi e validità.
     *
     * <p>Ordine dei controlli: la copertura di tutte le righe della richiesta (ciò che distingue
     * un'offerta completa da una bozza), lo stato e la scadenza della richiesta, e infine ciò che
     * riguarda il documento — validità dichiarata, validità non scaduta, fornitore ancora attivo.</p>
     */
    @Transactional
    public OfferDetailResponse submit(UUID offerId, CurrentActor actor) {
        Offer offer = findForActor(offerId, actor);
        Rfq rfq = offer.getRfq();
        LocalDate today = businessClock.today();
        offer.requireTransitionTo(OfferStatus.SUBMITTED);

        requireCompleteCoverage(offer, rfqService.linesOf(rfq.getId()),
                offerLineRepository.findDetailedByOfferId(offerId));
        requireAcceptsOffers(rfq, today);
        offer.submit(today, Instant.now(clock));
        return detailOf(offer);
    }

    /**
     * Ritira l'offerta prima dell'aggiudicazione, come alternativa alla cancellazione.
     *
     * <p>Dopo l'aggiudicazione della richiesta il ritiro non è più possibile: la decisione è presa
     * e il documento ne fa parte. Lo stato dell'offerta resta leggibile con il proprio esito.</p>
     */
    @Transactional
    public OfferDetailResponse withdraw(UUID offerId, CurrentActor actor) {
        Offer offer = findForActor(offerId, actor);
        if (offer.getRfq().getStatus() == RfqStatus.AWARDED) {
            throw new InvalidStateTransitionException(
                    "l'offerta del fornitore " + offer.getSupplier().getName()
                            + " (richiesta " + offer.getRfq().getNumber() + " già aggiudicata)",
                    offer.getStatus(), OfferStatus.WITHDRAWN);
        }
        offer.withdraw(Instant.now(clock));
        return detailOf(offer);
    }

    /**
     * Aggiudica la richiesta all'offerta indicata: l'operazione più delicata del progetto.
     *
     * <p>In un'unica transazione la richiesta passa ad {@code AWARDED} con il proprio istante,
     * l'offerta scelta diventa {@code SELECTED} e tutte le altre presentate diventano
     * {@code REJECTED}. Le verifiche avvengono prima di qualsiasi scrittura: stato della richiesta
     * (ammesso solo da inviata o chiusa), appartenenza dell'offerta alla richiesta, stato
     * dell'offerta, copertura di tutte le righe, validità non scaduta e fornitore attivo.</p>
     *
     * <p>La scadenza della <strong>richiesta</strong> non compare tra i controlli: un'offerta
     * ricevuta in tempo resta aggiudicabile anche dopo la data, altrimenti la scadenza della
     * richiesta deciderebbe al posto di chi compra. Al contrario la scadenza della
     * <strong>offerta</strong> blocca: il fornitore ha dichiarato fino a quando mantiene il
     * prezzo.</p>
     *
     * <p>Due aggiudicazioni simultanee non possono produrre due vincitori: la richiesta ha un
     * contatore di versione e il database ha un indice unico parziale sulle offerte selezionate.
     * La seconda fallisce con un conflitto e la transazione viene annullata per intero.</p>
     */
    @Transactional
    public RfqDetailResponse select(UUID rfqId, UUID offerId, CurrentActor actor) {
        Rfq rfq = rfqService.requireForActor(rfqId, actor);
        rfq.requireTransitionTo(RfqStatus.AWARDED);

        Offer selected = offerRepository.findByIdAndRfqId(offerId, rfqId)
                .orElseThrow(() -> new ResourceNotFoundException("Offerta non trovata"));
        selected.requireTransitionTo(OfferStatus.SELECTED);

        requireCompleteCoverage(selected, rfqService.linesOf(rfqId),
                offerLineRepository.findDetailedByOfferId(offerId));
        LocalDate today = businessClock.today();
        selected.requireNotExpired(today);
        if (!selected.getSupplier().isActive()) {
            throw new InactiveSupplierException(selected.getSupplier().getName(),
                    "non può essere selezionato");
        }

        // Le offerte da rifiutare si leggono prima delle modifiche: dopo, la query non le
        // troverebbe più come presentate.
        List<Offer> submitted = offerRepository.findByRfqIdAndStatusIn(rfqId,
                List.of(OfferStatus.SUBMITTED));
        Instant now = Instant.now(clock);
        selected.select(now);
        for (Offer other : submitted) {
            if (!other.getId().equals(selected.getId())) {
                other.reject(now);
            }
        }
        rfq.award(now);
        return rfqService.detailOf(rfq);
    }

    /**
     * Confronto delle offerte presentate: una matrice per riga della richiesta, senza classifica.
     *
     * <p>Le righe sono quelle della richiesta di offerta, quindi la quantità è la stessa per tutte
     * le offerte: i prezzi si confrontano senza normalizzazioni e senza conversioni di valuta. Le
     * offerte sono ordinate per nome del fornitore e i valori di ogni riga seguono lo stesso
     * ordine, così il documento è identico a ogni lettura e non suggerisce una scelta.</p>
     *
     * <p>Partecipano solo le offerte presentate, selezionate o rifiutate: bozze e offerte ritirate
     * non sono dichiarazioni del fornitore e non hanno un totale da confrontare.</p>
     */
    @Transactional(readOnly = true)
    public OfferComparisonResponse comparison(UUID rfqId, CurrentActor actor) {
        Rfq rfq = rfqService.requireForActor(rfqId, actor);
        LocalDate today = businessClock.today();
        List<RfqLine> rfqLines = rfqService.linesOf(rfqId);
        List<Offer> offers = offerRepository.findByRfqIdAndStatusIn(rfqId, COMPARABLE_STATUSES);
        Map<UUID, List<OfferLine>> linesByOffer = linesByOffer(offers);
        Map<UUID, BigDecimal> totals = totalsByOffer(offers, linesByOffer);

        Map<UUID, Map<UUID, OfferLine>> quotesByLine = new HashMap<>();
        for (List<OfferLine> lines : linesByOffer.values()) {
            for (OfferLine line : lines) {
                quotesByLine.computeIfAbsent(line.getRfqLine().getId(), key -> new HashMap<>())
                        .put(line.getOffer().getId(), line);
            }
        }

        List<OfferComparisonResponse.ComparisonLine> comparisonLines = rfqLines.stream()
                .map(rfqLine -> comparisonLine(rfqLine, offers,
                        quotesByLine.getOrDefault(rfqLine.getId(), Map.of())))
                .toList();
        List<OfferComparisonResponse.ComparisonOffer> comparisonOffers = offers.stream()
                .map(offer -> new OfferComparisonResponse.ComparisonOffer(offer.getId(),
                        offer.getSupplier().getId(), offer.getSupplier().getName(), offer.getStatus(),
                        totals.get(offer.getId()), offer.getCurrency(), offer.getValidUntil(),
                        offer.isExpired(today)))
                .toList();
        return new OfferComparisonResponse(rfq.getId(), rfq.getNumber(), configuredCurrency(),
                comparisonLines, comparisonOffers);
    }

    /**
     * Offerta per identificativo, nei limiti dell'ambito dell'attore.
     *
     * <p>È pubblico perché è il modo con cui gli altri moduli accedono al documento: chi crea un
     * ordine non usa il repository delle offerte, chiede a questo modulo. L'entità resta gestita
     * nella stessa transazione del chiamante.</p>
     */
    public Offer requireForActor(UUID offerId, CurrentActor actor) {
        return findForActor(offerId, actor);
    }

    /**
     * Righe dell'offerta con prodotto e riga della richiesta già caricati.
     *
     * <p>Serve a chi deve leggere prezzo e quantità per costruire un documento derivato: la
     * quantità, in particolare, non è copiata nell'offerta ma vive nella riga della richiesta.</p>
     */
    @Transactional(readOnly = true)
    public List<OfferLine> linesOf(UUID offerId) {
        return offerLineRepository.findDetailedByOfferId(offerId);
    }

    /** Offerta per identificativo, nei limiti dell'ambito dell'attore. */
    private Offer findForActor(UUID offerId, CurrentActor actor) {
        return offerRepository.findForActor(offerId, RecordScope.ownerId(actor))
                .orElseThrow(() -> new ResourceNotFoundException("Offerta non trovata"));
    }

    /** Dettaglio dell'offerta con le righe e il totale ricalcolato. */
    private OfferDetailResponse detailOf(Offer offer) {
        List<OfferLine> lines = offerLineRepository.findDetailedByOfferId(offer.getId());
        return mapper.toDetail(offer, lines, totalOf(lines), businessClock.today());
    }

    /**
     * Sostituisce le righe dell'offerta con quelle indicate.
     *
     * <p>Le righe nuove vengono risolte <strong>prima</strong> della cancellazione: una riga
     * inesistente, appartenente a un'altra richiesta o ripetuta produce un errore senza perdere le
     * righe già registrate. È lo stesso passo per la composizione di una bozza e per la creazione
     * da intake, che non ripete la regola.</p>
     */
    private void applyLines(Offer offer, List<OfferLineRequest> requests) {
        Map<UUID, RfqLine> rfqLines = resolveLines(offer.getRfq().getId(), requests);

        offerLineRepository.deleteByOfferId(offer.getId());
        List<OfferLine> lines = new ArrayList<>();
        for (OfferLineRequest lineRequest : requests) {
            OfferLine line = new OfferLine(offer, rfqLines.get(lineRequest.rfqLineId()),
                    lineRequest.unitPrice(), lineRequest.leadTimeDays());
            line.changeNote(textOrNull(lineRequest.note()));
            lines.add(line);
        }
        offerLineRepository.saveAll(lines);
    }

    /** Offerta di intake in forma di snapshot: i dati del documento, senza riferimenti interni. */
    private OfferIntakeSnapshot intakeSnapshotOf(Offer offer) {
        List<OfferIntakeSnapshot.Line> lines = offerLineRepository
                .findDetailedByOfferId(offer.getId()).stream()
                .map(line -> new OfferIntakeSnapshot.Line(line.getRfqLine().getProduct().getSku(),
                        line.getUnitPrice(), line.getLeadTimeDays(), line.getNote()))
                .toList();
        return new OfferIntakeSnapshot(offer.getId(), offer.getStatus(), offer.getSource(),
                offer.getRfq().getNumber(), offer.getSupplier().getVatNumber(), offer.getCurrency(),
                offer.getValidUntil(), offer.getNote(), lines);
    }

    /**
     * Una riga del confronto: quantità della richiesta e valori di ciascuna offerta nello stesso
     * ordine delle offerte.
     */
    private OfferComparisonResponse.ComparisonLine comparisonLine(RfqLine rfqLine, List<Offer> offers,
                                                                 Map<UUID, OfferLine> quotes) {
        List<OfferComparisonResponse.ComparisonQuote> quoteResponses = new ArrayList<>();
        for (Offer offer : offers) {
            OfferLine line = quotes.get(offer.getId());
            if (line != null) {
                quoteResponses.add(new OfferComparisonResponse.ComparisonQuote(offer.getId(),
                        line.getUnitPrice(),
                        MoneyAmounts.lineTotal(line.getUnitPrice(), rfqLine.getQuantityRequested()),
                        line.getLeadTimeDays(), line.getNote()));
            }
        }
        return new OfferComparisonResponse.ComparisonLine(rfqLine.getId(),
                rfqLine.getProduct().getId(), rfqLine.getProduct().getSku(),
                rfqLine.getProduct().getName(), rfqLine.getProduct().getUnitOfMeasure(),
                rfqLine.getQuantityRequested(), quoteResponses);
    }

    /** Totale di un'offerta: somma delle righe già arrotondate. */
    private static BigDecimal totalOf(List<OfferLine> lines) {
        return MoneyAmounts.documentTotal(lines.stream()
                .map(line -> MoneyAmounts.lineTotal(line.getUnitPrice(),
                        line.getRfqLine().getQuantityRequested()))
                .toList());
    }

    /** Righe di tutte le offerte in una sola query, raggruppate per offerta. */
    private Map<UUID, List<OfferLine>> linesByOffer(Collection<Offer> offers) {
        if (offers.isEmpty()) {
            return Map.of();
        }
        List<UUID> offerIds = offers.stream().map(Offer::getId).toList();
        return offerLineRepository.findDetailedByOfferIdIn(offerIds).stream()
                .collect(Collectors.groupingBy(line -> line.getOffer().getId()));
    }

    /** Totale per offerta, con {@code 0.00} per le offerte che non hanno ancora righe. */
    private static Map<UUID, BigDecimal> totalsByOffer(Collection<Offer> offers,
                                                       Map<UUID, List<OfferLine>> linesByOffer) {
        Map<UUID, BigDecimal> totals = new HashMap<>();
        for (Offer offer : offers) {
            totals.put(offer.getId(),
                    totalOf(linesByOffer.getOrDefault(offer.getId(), List.of())));
        }
        return totals;
    }

    /**
     * Risolve le righe da quotare, distinguendo tre errori diversi.
     *
     * <p>Una riga inesistente è un 404 (la risorsa indicata non c'è), una riga di un'altra
     * richiesta è un 400 sul campo (il client ha composto male il payload) e una riga ripetuta è un
     * 409 (il documento violerebbe il proprio vincolo di unicità). La mappa conserva l'ordine di
     * richiesta e dà accesso alla riga già caricata, senza una seconda query.</p>
     */
    private Map<UUID, RfqLine> resolveLines(UUID rfqId, List<OfferLineRequest> requests) {
        Map<UUID, RfqLine> resolved = new LinkedHashMap<>();
        for (int index = 0; index < requests.size(); index++) {
            OfferLineRequest request = requests.get(index);
            if (request == null) {
                throw new InvalidRequestException("lines", "Riga mancante nell'elenco");
            }
            RfqLine rfqLine = rfqService.findLine(request.rfqLineId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Riga della richiesta di offerta non trovata"));
            if (!rfqLine.getRfq().getId().equals(rfqId)) {
                throw new InvalidRequestException("lines[" + index + "].rfqLineId",
                        "La riga appartiene a un'altra richiesta di offerta");
            }
            if (resolved.containsKey(request.rfqLineId())) {
                throw new DuplicateOfferLineException(rfqLine.getProduct().getSku());
            }
            resolved.put(request.rfqLineId(), rfqLine);
        }
        return resolved;
    }

    /**
     * Verifica che l'offerta quoti ogni riga della richiesta, una sola volta.
     *
     * @throws OfferIncompleteException se manca una riga o se il documento ne contiene di estranee
     */
    private static void requireCompleteCoverage(Offer offer, List<RfqLine> rfqLines,
                                                List<OfferLine> offerLines) {
        Set<UUID> quoted = offerLines.stream()
                .map(line -> line.getRfqLine().getId())
                .collect(Collectors.toSet());
        List<String> missing = rfqLines.stream()
                .filter(rfqLine -> !quoted.contains(rfqLine.getId()))
                .map(rfqLine -> rfqLine.getProduct().getSku())
                .toList();
        if (missing.isEmpty() && offerLines.size() == rfqLines.size()) {
            return;
        }
        throw new OfferIncompleteException("L'offerta del fornitore "
                + offer.getSupplier().getName() + " per la richiesta " + offer.getRfq().getNumber()
                + " non copre tutte le righe"
                + (missing.isEmpty() ? "" : ": mancano " + String.join(", ", missing)));
    }

    /**
     * La richiesta deve essere inviata e non scaduta: due condizioni distinte, lo stesso rifiuto.
     *
     * <p>Una richiesta chiusa non accetta risposte — la chiusura è la fine dichiarata della
     * raccolta — e una richiesta scaduta nemmeno, anche se resta inviata: nessun processo
     * pianificato cambia lo stato alla data.</p>
     */
    private static void requireAcceptsOffers(Rfq rfq, LocalDate today) {
        if (rfq.getStatus() != RfqStatus.SENT) {
            throw new RfqNotAcceptingOffersException(rfq.getNumber(),
                    "lo stato è " + rfq.getStatus());
        }
        if (rfq.getDueDate() != null && rfq.getDueDate().isBefore(today)) {
            throw new RfqNotAcceptingOffersException(rfq.getNumber(),
                    "la scadenza è passata (" + rfq.getDueDate() + ")");
        }
    }

    /**
     * Valuta configurata, unica ammessa: nessuna conversione e nessun confronto tra valute.
     *
     * <p>È pubblica perché l'endpoint di intake elenca fra i problemi una valuta diversa da questa:
     * la regola resta di questo modulo e viene solo interrogata, non ripetuta.</p>
     */
    public String configuredCurrency() {
        return properties.currency().trim().toUpperCase(Locale.ROOT);
    }

    /** La valuta del payload è facoltativa, ma se c'è deve essere quella configurata. */
    private String currency(String requested) {
        String configured = configuredCurrency();
        if (requested == null || requested.isBlank()) {
            return configured;
        }
        if (!configured.equals(requested.trim().toUpperCase(Locale.ROOT))) {
            throw new InvalidRequestException("currency",
                    "Valuta non ammessa: il sistema accetta solo " + configured);
        }
        return configured;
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
