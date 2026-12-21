package com.supplierops.intake.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.supplierops.common.error.ApiFieldError;
import com.supplierops.common.error.IdempotencyKeyReusedException;
import com.supplierops.common.error.IntakeValidationException;
import com.supplierops.common.time.BusinessClock;
import com.supplierops.intake.dto.IntakeOfferRequest;
import com.supplierops.intake.dto.IntakeOfferRequest.IntakeOfferLine;
import com.supplierops.intake.dto.IntakeOfferResponse;
import com.supplierops.intake.dto.IntakeOfferResult;
import com.supplierops.offer.dto.OfferDetailResponse;
import com.supplierops.offer.dto.OfferIntakeSnapshot;
import com.supplierops.offer.dto.OfferLineRequest;
import com.supplierops.offer.service.OfferService;
import com.supplierops.rfq.domain.Rfq;
import com.supplierops.rfq.domain.RfqLine;
import com.supplierops.rfq.domain.RfqStatus;
import com.supplierops.rfq.service.RfqService;
import com.supplierops.supplier.domain.Supplier;
import com.supplierops.supplier.domain.VatNumber;
import com.supplierops.supplier.service.SupplierService;

import tools.jackson.databind.JsonNode;

/**
 * Casi d'uso dell'intake: dalla chiamata HTTP alla bozza di offerta, con idempotenza.
 *
 * <p>Il service fa tre cose in quest'ordine, e l'ordine è parte del comportamento:</p>
 * <ol>
 *   <li><strong>legge</strong> il corpo e si ferma se la forma non torna (campi mancanti, tipi
 *       sbagliati, campi che il contratto non ammette): un corpo che non si capisce non può
 *       corrispondere a nessuna offerta;</li>
 *   <li><strong>riconosce la chiave di idempotenza</strong>: se ha già prodotto un'offerta, il
 *       corpo viene confrontato con quella e la risposta è {@code 200} (stesso contenuto) o
 *       {@code 409} (contenuto diverso). Il controllo viene prima della validazione perché una
 *       ripetizione deve ritrovare la propria offerta, non finire fra i problemi come «esiste già
 *       un'offerta per questo fornitore»;</li>
 *   <li><strong>valida tutto il resto</strong> contro l'archivio, accumulando i problemi e
 *       sollevandoli insieme con {@code 422} — richiesta inesistente o non inviata, fornitore
 *       inesistente, disattivato o non invitato, valuta diversa da quella configurata, validità
 *       mancante o scaduta, SKU inesistenti o ripetuti, copertura incompleta, prezzi non
 *       positivi.</li>
 * </ol>
 *
 * <p>Se non resta nulla da segnalare, la bozza nasce chiamando {@link OfferService}: le regole
 * dell'offerta — richiesta che accetta risposte, fornitore invitato e attivo, una sola offerta per
 * coppia, righe risolte contro la richiesta — vivono lì e non vengono riscritte. L'intake decide
 * solo <em>cosa dire</em> quando qualcosa non torna; chi scrive e chi rifiuta in ultima istanza
 * resta il modulo offerte, che solleva le proprie eccezioni se una regola cambia.</p>
 *
 * <p>Il metodo è transazionale: le entità lette restano gestite fino alla creazione e una bozza
 * nasce con le sue righe o non nasce affatto.</p>
 */
@Service
public class IntakeOfferService {

    private final IntakeOfferParser parser;
    private final OfferService offerService;
    private final RfqService rfqService;
    private final SupplierService supplierService;
    private final BusinessClock businessClock;

    public IntakeOfferService(IntakeOfferParser parser,
                              OfferService offerService,
                              RfqService rfqService,
                              SupplierService supplierService,
                              BusinessClock businessClock) {
        this.parser = parser;
        this.offerService = offerService;
        this.rfqService = rfqService;
        this.supplierService = supplierService;
        this.businessClock = businessClock;
    }

    /**
     * Elabora una chiamata di intake.
     *
     * @param body corpo della richiesta, come albero JSON
     * @param idempotencyKey chiave di idempotenza già verificata dal filtro (non vuota)
     * @return esito con il corpo della risposta e l'indicazione se l'offerta è stata creata ora
     * @throws IntakeValidationException se qualcosa non torna: elenco completo, nessuna scrittura
     * @throws IdempotencyKeyReusedException se la chiave esiste già con un contenuto diverso
     */
    @Transactional
    public IntakeOfferResult submit(JsonNode body, String idempotencyKey) {
        List<ApiFieldError> problems = new ArrayList<>();
        IntakeOfferRequest request = parser.parse(body, problems);
        throwIfProblems(problems);

        Optional<OfferIntakeSnapshot> existing = offerService.findIntakeSnapshot(idempotencyKey);
        if (existing.isPresent()) {
            return replayOf(request, existing.get());
        }

        LocalDate today = businessClock.today();
        Rfq rfq = rfqService.findByNumber(request.rfqNumber()).orElse(null);
        Supplier supplier = supplierService.findByVatNumber(request.supplierVatNumber()).orElse(null);
        Map<String, RfqLine> rfqLinesBySku = validate(request, rfq, supplier, today, problems);
        if (!problems.isEmpty()) {
            // Due chiamate con la stessa chiave possono superare insieme il controllo di
            // idempotenza: la seconda trova poi l'offerta della prima fra i problemi («il
            // fornitore ha già un'offerta»). Prima di rifiutare si riguarda la chiave, perché
            // l'offerta appena creata potrebbe essere quella di questa stessa chiamata. La
            // rilettura vede i commit avvenuti nel frattempo; se non c'è nulla, i problemi
            // restano quelli elencati.
            Optional<OfferIntakeSnapshot> raced = offerService.findIntakeSnapshot(idempotencyKey);
            if (raced.isPresent()) {
                return replayOf(request, raced.get());
            }
            throw new IntakeValidationException(problems);
        }

        List<OfferLineRequest> lines = request.lines().stream()
                .map(line -> new OfferLineRequest(rfqLinesBySku.get(line.sku()).getId(),
                        line.unitPrice(), line.leadTimeDays(), line.note()))
                .toList();
        OfferDetailResponse created = offerService.createFromIntake(rfq, supplier, idempotencyKey,
                normalizedCurrency(request.currency()), request.validUntil(), request.note(), lines);
        return IntakeOfferResult.created(new IntakeOfferResponse(created.id(), created.status(),
                created.source(), rfq.getNumber(), supplier.getVatNumber(), lines.size()));
    }

    /**
     * Controlla i riferimenti del documento contro l'archivio e restituisce le righe della
     * richiesta indicizzate per SKU.
     *
     * <p>Ogni controllo aggiunge una voce e nessuno interrompe gli altri: è il punto in cui nasce
     * la differenza fra un {@code 422} utile e uno inutile. Se la richiesta o il fornitore non
     * esistono, i controlli che li riguardano vengono saltati — non c'è nulla su cui verificarli —
     * ma gli altri (valuta, validità, prezzi) vengono fatti lo stesso.</p>
     */
    private Map<String, RfqLine> validate(IntakeOfferRequest request, Rfq rfq, Supplier supplier,
                                          LocalDate today, List<ApiFieldError> problems) {
        if (rfq == null) {
            problems.add(new ApiFieldError("rfqNumber",
                    "Richiesta di offerta inesistente: " + request.rfqNumber()));
        } else {
            if (rfq.getStatus() != RfqStatus.SENT) {
                problems.add(new ApiFieldError("rfqNumber", "La richiesta " + rfq.getNumber()
                        + " è in stato " + rfq.getStatus() + " e non accetta offerte"));
            }
            if (rfq.getDueDate() != null && rfq.getDueDate().isBefore(today)) {
                problems.add(new ApiFieldError("rfqNumber", "La richiesta " + rfq.getNumber()
                        + " è scaduta il " + rfq.getDueDate()));
            }
        }

        if (supplier == null) {
            problems.add(new ApiFieldError("supplierVatNumber",
                    "Fornitore inesistente: nessuna anagrafica con partita IVA "
                            + VatNumber.normalize(request.supplierVatNumber())));
        } else {
            if (!supplier.isActive()) {
                problems.add(new ApiFieldError("supplierVatNumber",
                        "Il fornitore " + supplier.getName() + " è disattivato"));
            }
            if (rfq != null && !rfqService.isInvited(rfq.getId(), supplier.getId())) {
                problems.add(new ApiFieldError("supplierVatNumber", "Il fornitore "
                        + supplier.getName() + " non è invitato alla richiesta " + rfq.getNumber()));
            }
            if (rfq != null && offerService.existsFor(rfq.getId(), supplier.getId())) {
                problems.add(new ApiFieldError("supplierVatNumber", "Il fornitore "
                        + supplier.getName() + " ha già un'offerta per la richiesta "
                        + rfq.getNumber()));
            }
        }

        String configured = offerService.configuredCurrency();
        if (!configured.equals(normalizedCurrency(request.currency()))) {
            problems.add(new ApiFieldError("currency",
                    "Valuta non ammessa: il sistema accetta solo " + configured));
        }
        if (request.validUntil().isBefore(today)) {
            problems.add(new ApiFieldError("validUntil",
                    "La validità dichiarata è già scaduta (" + request.validUntil() + ")"));
        }

        Map<String, RfqLine> rfqLinesBySku = new LinkedHashMap<>();
        if (rfq != null) {
            for (RfqLine line : rfqService.linesOf(rfq.getId())) {
                rfqLinesBySku.put(line.getProduct().getSku(), line);
            }
        }
        validateLines(request, rfq, rfqLinesBySku, problems);
        return rfqLinesBySku;
    }

    /**
     * Controlla le righe del documento: prezzi, tempi, SKU e copertura della richiesta.
     *
     * <p>La copertura è la stessa regola che il dominio chiede per presentare un'offerta: qui
     * diventa un elenco di SKU mancanti, che è più utile di un «offerta incompleta». Uno SKU
     * inesistente e una riga mancante possono comparire insieme: il documento può sbagliare un
     * codice e dimenticare un'altra riga, e chi corregge deve saperlo in un colpo solo.</p>
     */
    private void validateLines(IntakeOfferRequest request, Rfq rfq,
                               Map<String, RfqLine> rfqLinesBySku, List<ApiFieldError> problems) {
        Set<String> quoted = new HashSet<>();
        for (int index = 0; index < request.lines().size(); index++) {
            IntakeOfferLine line = request.lines().get(index);
            String path = "lines[" + index + "]";
            if (line.unitPrice() != null && line.unitPrice().compareTo(BigDecimal.ZERO) <= 0) {
                problems.add(new ApiFieldError(path + ".unitPrice",
                        "Il prezzo unitario deve essere maggiore di zero"));
            }
            if (line.leadTimeDays() != null && line.leadTimeDays() < 0) {
                problems.add(new ApiFieldError(path + ".leadTimeDays",
                        "I giorni di consegna non possono essere negativi"));
            }
            if (line.sku() == null) {
                continue;
            }
            if (!quoted.add(line.sku())) {
                problems.add(new ApiFieldError(path + ".sku", "Lo SKU " + line.sku()
                        + " compare due volte nel documento"));
                continue;
            }
            if (rfq != null && !rfqLinesBySku.containsKey(line.sku())) {
                problems.add(new ApiFieldError(path + ".sku", "SKU " + line.sku()
                        + " inesistente fra le righe della richiesta " + rfq.getNumber()));
            }
        }
        if (rfq == null) {
            return;
        }
        for (RfqLine rfqLine : rfqLinesBySku.values()) {
            String sku = rfqLine.getProduct().getSku();
            if (!quoted.contains(sku)) {
                problems.add(new ApiFieldError("lines", "Manca una riga per lo SKU " + sku
                        + " richiesto dalla richiesta " + rfq.getNumber()));
            }
        }
    }


    /**
     * Risposta a una chiave già conosciuta: stessa offerta oppure conflitto.
     *
     * <p>Il confronto avviene fra il corpo ricevuto e ciò che l'offerta dichiara, campo per campo e
     * riga per riga. Se coincide, la chiamata è una ripetizione andata a buon fine: {@code 200} con
     * la stessa offerta e nessuna scrittura. Se differisce, la chiave è stata riusata per un
     * contenuto diverso: {@code 409} e nessuna modifica.</p>
     */
    private IntakeOfferResult replayOf(IntakeOfferRequest request, OfferIntakeSnapshot snapshot) {
        if (!sameContent(request, snapshot)) {
            throw new IdempotencyKeyReusedException();
        }
        return IntakeOfferResult.replayed(new IntakeOfferResponse(snapshot.offerId(),
                snapshot.status(), snapshot.source(), snapshot.rfqNumber(),
                snapshot.supplierVatNumber(), snapshot.lines().size()));
    }

    /**
     * Dice se il corpo corrisponde a un'offerta già creata.
     *
     * <p>I confronti sono di valore e non di forma: la partita IVA si normalizza, la valuta si porta
     * in maiuscolo, i prezzi si confrontano con {@code compareTo} (la scala del JSON non è parte
     * del contratto: {@code 12.5} e {@code 12.5000} sono lo stesso prezzo). I campi qui sono tutti
     * valorizzati perché il parser ha già scartato i corpi incompleti.</p>
     */
    private static boolean sameContent(IntakeOfferRequest request, OfferIntakeSnapshot snapshot) {
        if (!request.rfqNumber().equals(snapshot.rfqNumber())) {
            return false;
        }
        if (!VatNumber.normalize(request.supplierVatNumber()).equals(snapshot.supplierVatNumber())) {
            return false;
        }
        if (!normalizedCurrency(request.currency()).equals(snapshot.currency())) {
            return false;
        }
        if (!request.validUntil().equals(snapshot.validUntil())) {
            return false;
        }
        if (!Objects.equals(request.note(), snapshot.note())) {
            return false;
        }
        if (request.lines().size() != snapshot.lines().size()) {
            return false;
        }
        Map<String, OfferIntakeSnapshot.Line> stored = new HashMap<>();
        for (OfferIntakeSnapshot.Line line : snapshot.lines()) {
            stored.put(line.sku(), line);
        }
        for (IntakeOfferLine line : request.lines()) {
            OfferIntakeSnapshot.Line storedLine = stored.get(line.sku());
            if (storedLine == null) {
                return false;
            }
            if (line.unitPrice().compareTo(storedLine.unitPrice()) != 0) {
                return false;
            }
            if (!line.leadTimeDays().equals(storedLine.leadTimeDays())) {
                return false;
            }
            if (!Objects.equals(line.note(), storedLine.note())) {
                return false;
            }
        }
        return true;
    }

    /** Valuta come la confronta il dominio: senza spazi e in maiuscolo. */
    private static String normalizedCurrency(String currency) {
        return currency.trim().toUpperCase(Locale.ROOT);
    }

    /** Un elenco vuoto prosegue; qualunque problema produce il {@code 422} con tutto l'elenco. */
    private static void throwIfProblems(List<ApiFieldError> problems) {
        if (!problems.isEmpty()) {
            throw new IntakeValidationException(problems);
        }
    }
}
