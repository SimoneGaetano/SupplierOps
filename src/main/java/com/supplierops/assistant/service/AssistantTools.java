package com.supplierops.assistant.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.supplierops.catalog.dto.ProductResponse;
import com.supplierops.catalog.service.ProductService;
import com.supplierops.common.error.ApiException;
import com.supplierops.common.error.InvalidRequestException;
import com.supplierops.common.pagination.PageResponse;
import com.supplierops.delivery.dto.DeliverySummaryResponse;
import com.supplierops.delivery.service.DeliveryService;
import com.supplierops.incident.domain.IncidentStatus;
import com.supplierops.incident.domain.IncidentType;
import com.supplierops.incident.dto.IncidentDetailResponse;
import com.supplierops.incident.dto.IncidentSummaryResponse;
import com.supplierops.incident.service.IncidentService;
import com.supplierops.offer.dto.OfferComparisonResponse;
import com.supplierops.offer.dto.OfferDetailResponse;
import com.supplierops.offer.dto.OfferLineResponse;
import com.supplierops.offer.dto.OfferSummaryResponse;
import com.supplierops.offer.service.OfferService;
import com.supplierops.order.domain.OrderStatus;
import com.supplierops.order.dto.OrderDetailResponse;
import com.supplierops.order.dto.OrderLineResponse;
import com.supplierops.order.dto.OrderSummaryResponse;
import com.supplierops.order.service.PurchaseOrderService;
import com.supplierops.report.dto.ReportCountsResponse;
import com.supplierops.report.dto.SupplierMetricsResponse;
import com.supplierops.report.dto.SupplierReportDetailResponse;
import com.supplierops.report.dto.SupplierReportResponse;
import com.supplierops.report.service.ReportService;
import com.supplierops.rfq.domain.RfqStatus;
import com.supplierops.rfq.dto.RfqDetailResponse;
import com.supplierops.rfq.dto.RfqInvitedSupplierResponse;
import com.supplierops.rfq.dto.RfqLineResponse;
import com.supplierops.rfq.dto.RfqResponse;
import com.supplierops.rfq.service.RfqService;
import com.supplierops.search.dto.SearchItemResponse;
import com.supplierops.search.dto.SearchResponse;
import com.supplierops.search.dto.SearchSectionResponse;
import com.supplierops.search.service.SearchService;
import com.supplierops.supplier.dto.SupplierDetailResponse;
import com.supplierops.supplier.service.SupplierService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Gli strumenti dell'assistente: <strong>dodici letture tipizzate, nessuna scrittura</strong>.
 *
 * <p>Ogni strumento è una funzione con parametri tipizzati che chiama il service pubblico di un
 * altro modulo passando l'attore autenticato ({@code CurrentActor}): permessi e ambito dei record
 * sono quelli di sempre, perché sono gli stessi service delle API. Il modulo non tocca alcun
 * repository e non conosce alcun caso d'uso di scrittura: un'operazione che non esiste come
 * strumento non può essere eseguita, nemmeno se il modello la chiede per nome.</p>
 *
 * <p>Le risposte sono <strong>volutamente compatte</strong>: pochi campi essenziali e liste limitate
 * a poche righe, perché il modello deve sintetizzare e non scaricare il database (i piani gratuiti
 * hanno tetti di token al minuto). Un errore di lettura — documento inesistente o fuori ambito,
 * parametro sbagliato — non interrompe il turno: torna al modello come {@code {"error": …}}, così
 * può spiegare il blocco. Ogni record restituito viene registrato in
 * {@link AssistantToolContext}: è l'unica sorgente delle citazioni.</p>
 */
@Service
public class AssistantTools {

    private static final Logger LOGGER = LoggerFactory.getLogger(AssistantTools.class);

    /** Righe restituite al massimo da uno strumento di elenco. */
    static final int MAX_LIST = 8;

    /** Righe di documento (ordine, offerta, confronto) incluse in un dettaglio. */
    private static final int MAX_LINES = 10;

    /** Elementi collegati (consegne, incidenti, offerte, invitati) inclusi in un dettaglio. */
    private static final int MAX_CHILDREN = 5;

    /** Lunghezza oltre la quale un testo libero viene accorciato. */
    private static final int MAX_TEXT = 160;

    /**
     * Schemi degli strumenti nel formato {@code tools} del protocollo Chat Completions
     * (OpenAI-compatibile: Groq, Gemini, OpenAI, Ollama). Compatto di proposito: ogni descrizione
     * costa token a ogni chiamata.
     */
    private static final String TOOLS_SCHEMA = """
            [
              {"type":"function","function":{"name":"search_global","description":"Cerca un testo fra fornitori, prodotti, RFQ, ordini e incidenti visibili all'utente.","parameters":{"type":"object","properties":{"q":{"type":"string","description":"testo da cercare"},"types":{"type":"array","items":{"type":"string"},"description":"sezioni: suppliers, products, rfqs, orders, incidents"}},"required":["q"]}}},
              {"type":"function","function":{"name":"list_orders","description":"Elenco ordini visibili, dal piu recente: numero, fornitore, stato, adempimento, totale.","parameters":{"type":"object","properties":{"status":{"type":"string","description":"DRAFT, PENDING_APPROVAL, APPROVED, REJECTED, CANCELLED"},"q":{"type":"string","description":"testo su numero o fornitore"},"limit":{"type":"integer","description":"max righe (default 8)"}}}}},
              {"type":"function","function":{"name":"get_order","description":"Dettaglio ordine: righe, totali, consegne e incidenti collegati.","parameters":{"type":"object","properties":{"orderId":{"type":"string","description":"UUID dell'ordine, oppure il numero PO-anno-######"}},"required":["orderId"]}}},
              {"type":"function","function":{"name":"list_rfqs","description":"Elenco richieste di offerta visibili, dalla piu recente.","parameters":{"type":"object","properties":{"status":{"type":"string","description":"DRAFT, SENT, CLOSED, AWARDED, CANCELLED"},"q":{"type":"string","description":"testo su numero o titolo"},"limit":{"type":"integer","description":"max righe (default 8)"}}}}},
              {"type":"function","function":{"name":"get_rfq","description":"Dettaglio richiesta di offerta: righe, invitati, offerte ricevute e confronto.","parameters":{"type":"object","properties":{"rfqId":{"type":"string","description":"UUID della richiesta, oppure il numero RFQ-anno-######"}},"required":["rfqId"]}}},
              {"type":"function","function":{"name":"get_offer","description":"Dettaglio offerta: stato, totale, validita, righe con prezzi e tempi.","parameters":{"type":"object","properties":{"offerId":{"type":"string","description":"UUID dell'offerta"}},"required":["offerId"]}}},
              {"type":"function","function":{"name":"get_supplier","description":"Anagrafica fornitore con i contatti.","parameters":{"type":"object","properties":{"supplierId":{"type":"string","description":"UUID del fornitore"}},"required":["supplierId"]}}},
              {"type":"function","function":{"name":"get_product","description":"Anagrafica di un prodotto di catalogo.","parameters":{"type":"object","properties":{"productId":{"type":"string","description":"UUID del prodotto"}},"required":["productId"]}}},

              {"type":"function","function":{"name":"list_supplier_kpis","description":"KPI per fornitore su una finestra di date (default ultimi 90 giorni), per nome.","parameters":{"type":"object","properties":{"from":{"type":"string","description":"data iniziale AAAA-MM-GG"},"to":{"type":"string","description":"data finale AAAA-MM-GG"},"limit":{"type":"integer","description":"max righe (default 8)"}}}}},
              {"type":"function","function":{"name":"get_supplier_kpis","description":"KPI di un fornitore con i conteggi: on-time, fill rate, lead time, incidenti.","parameters":{"type":"object","properties":{"supplierId":{"type":"string","description":"UUID del fornitore"},"from":{"type":"string","description":"data iniziale AAAA-MM-GG"},"to":{"type":"string","description":"data finale AAAA-MM-GG"}},"required":["supplierId"]}}},
              {"type":"function","function":{"name":"list_incidents","description":"Elenco incidenti visibili, dal piu recente, con stato e tipo.","parameters":{"type":"object","properties":{"status":{"type":"string","description":"OPEN, RESOLVED, REJECTED"},"type":{"type":"string","description":"LATE_DELIVERY, SHORT_QUANTITY, DAMAGED_GOODS, WRONG_ITEM, OTHER"},"limit":{"type":"integer","description":"max righe (default 8)"}}}}},
              {"type":"function","function":{"name":"get_incident","description":"Dettaglio incidente con descrizione e nota di chiusura.","parameters":{"type":"object","properties":{"incidentId":{"type":"string","description":"UUID dell'incidente"}},"required":["incidentId"]}}}
            ]
            """;

    private final SearchService searchService;
    private final SupplierService supplierService;
    private final ProductService productService;
    private final RfqService rfqService;
    private final OfferService offerService;
    private final PurchaseOrderService purchaseOrderService;
    private final DeliveryService deliveryService;
    private final IncidentService incidentService;
    private final ReportService reportService;
    private final JsonMapper jsonMapper;
    private final JsonNode schema;

    public AssistantTools(SearchService searchService, SupplierService supplierService,
                          ProductService productService, RfqService rfqService,
                          OfferService offerService, PurchaseOrderService purchaseOrderService,
                          DeliveryService deliveryService, IncidentService incidentService,
                          ReportService reportService, JsonMapper jsonMapper) {
        this.searchService = searchService;
        this.supplierService = supplierService;
        this.productService = productService;
        this.rfqService = rfqService;
        this.offerService = offerService;
        this.purchaseOrderService = purchaseOrderService;
        this.deliveryService = deliveryService;
        this.incidentService = incidentService;
        this.reportService = reportService;
        this.jsonMapper = jsonMapper;
        this.schema = jsonMapper.readTree(TOOLS_SCHEMA);
    }

    /** Schemi JSON degli strumenti, così come viaggiano nella richiesta al modello. */
    public JsonNode schema() {
        return schema;
    }


    /**
     * Esegue lo strumento chiesto dal modello e restituisce il risultato come JSON compatto.
     *
     * @param name nome dello strumento chiesto dal modello
     * @param arguments argomenti già letti come albero JSON (possono essere {@code null})
     * @param context contesto del turno: attore autenticato e citazioni raccolte
     * @return JSON del risultato, oppure {@code {"error": …, "detail": …}} se la lettura non è
     *     possibile
     */
    public String execute(String name, JsonNode arguments, AssistantToolContext context) {
        try {
            return switch (name == null ? "" : name) {
                case "search_global" -> searchGlobal(arguments, context);
                case "list_orders" -> listOrders(arguments, context);
                case "get_order" -> getOrder(arguments, context);
                case "list_rfqs" -> listRfqs(arguments, context);
                case "get_rfq" -> getRfq(arguments, context);
                case "get_offer" -> getOffer(arguments, context);
                case "get_supplier" -> getSupplier(arguments, context);
                case "get_product" -> getProduct(arguments, context);
                case "list_supplier_kpis" -> listSupplierKpis(arguments, context);
                case "get_supplier_kpis" -> getSupplierKpis(arguments, context);
                case "list_incidents" -> listIncidents(arguments, context);
                case "get_incident" -> getIncident(arguments, context);
                default -> error("tool_not_available",
                        "Strumento non disponibile: l'assistente può solo leggere");
            };
        } catch (ApiException exception) {
            // Documento inesistente, fuori ambito o parametro non valido: è un fatto da riferire,
            // non un guasto. Il modello lo legge e lo spiega all'utente.
            return error(exception.getCode().code(), exception.getMessage());
        } catch (RuntimeException exception) {
            // Un difetto dello strumento non deve diventare un 500 della chat: si logga il tipo e
            // si dice al modello che la lettura non è riuscita.
            LOGGER.warn("Strumento {} non riuscito: {}", name, exception.getClass().getSimpleName());
            return error("tool_failed", "Lettura non riuscita");
        }
    }

    // --- Ricerca ed elenchi ---

    private String searchGlobal(JsonNode args, AssistantToolContext context) {
        String query = text(args, "q");
        if (query == null) {
            return error("invalid_argument", "Serve il parametro q");
        }
        SearchResponse response = searchService.search(query, types(args), context.actor());
        List<Map<String, Object>> results = new ArrayList<>();
        addSection(results, response.suppliers(), context);
        addSection(results, response.products(), context);
        addSection(results, response.rfqs(), context);
        addSection(results, response.orders(), context);
        addSection(results, response.incidents(), context);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("query", response.query());
        body.put("results", results);
        return json(body);
    }

    /** Aggiunge una sezione della ricerca, fermandosi al tetto delle righe. */
    private static void addSection(List<Map<String, Object>> results, SearchSectionResponse section,
                                   AssistantToolContext context) {
        for (SearchItemResponse item : section.items()) {
            if (results.size() >= MAX_LIST) {
                return;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("type", item.kind().name());
            row.put("id", item.id());
            put(row, "label", shorten(item.label()));
            put(row, "detail", shorten(item.detail()));
            put(row, "status", item.status());
            results.add(row);
            context.cite(item.id(), item.kind().name(), item.label(),
                    route(item.kind().name(), item.id()));
        }
    }


    private String listOrders(JsonNode args, AssistantToolContext context) {
        int limit = limit(args, MAX_LIST);
        OrderStatus status = enumArg(args, "status", OrderStatus.class);
        Pageable pageable = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<OrderSummaryResponse> page = purchaseOrderService.list(pageable, text(args, "q"),
                status, context.actor());
        List<Map<String, Object>> orders = new ArrayList<>();
        for (OrderSummaryResponse order : page.content()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", order.id());
            row.put("number", order.number());
            put(row, "supplier", order.supplierName());
            row.put("status", order.status().name());
            row.put("fulfillment", order.fulfillmentStatus().name());
            row.put("total", order.totalAmount());
            row.put("currency", order.currency());
            put(row, "createdAt", when(order.createdAt()));
            orders.add(row);
            context.cite(order.id(), "ORDER", order.number(), route("ORDER", order.id()));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("total", page.totalElements());
        body.put("orders", orders);
        return json(body);
    }

    private String listRfqs(JsonNode args, AssistantToolContext context) {
        int limit = limit(args, MAX_LIST);
        RfqStatus status = enumArg(args, "status", RfqStatus.class);
        Pageable pageable = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<RfqResponse> page = rfqService.list(pageable, text(args, "q"), status,
                context.actor());
        List<Map<String, Object>> rfqs = new ArrayList<>();
        for (RfqResponse rfq : page.content()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rfq.id());
            row.put("number", rfq.number());
            put(row, "title", shorten(rfq.title()));
            row.put("status", rfq.status().name());
            put(row, "dueDate", when(rfq.dueDate()));
            rfqs.add(row);
            context.cite(rfq.id(), "RFQ", rfq.number(), route("RFQ", rfq.id()));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("total", page.totalElements());
        body.put("rfqs", rfqs);
        return json(body);
    }

    private String listIncidents(JsonNode args, AssistantToolContext context) {
        int limit = limit(args, MAX_LIST);
        IncidentStatus status = enumArg(args, "status", IncidentStatus.class);
        IncidentType type = enumArg(args, "type", IncidentType.class);
        Pageable pageable = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "openedAt"));
        PageResponse<IncidentSummaryResponse> page = incidentService.list(pageable, null, status,
                type, context.actor());
        List<Map<String, Object>> incidents = new ArrayList<>();
        for (IncidentSummaryResponse incident : page.content()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", incident.id());
            row.put("orderId", incident.orderId());
            put(row, "orderNumber", incident.orderNumber());
            row.put("type", incident.type().name());
            row.put("status", incident.status().name());
            put(row, "description", shorten(incident.description()));
            put(row, "openedAt", when(incident.openedAt()));
            incidents.add(row);
            context.cite(incident.id(), "INCIDENT", "Incidente " + incident.type().name(),
                    route("INCIDENT", incident.id()));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("total", page.totalElements());
        body.put("incidents", incidents);
        return json(body);
    }


    // --- Dettagli ---

    private String getOrder(JsonNode args, AssistantToolContext context) {
        UUID orderId = resolveOrderId(args, context);
        if (orderId == null) {
            return error("invalid_argument",
                    "Ordine non trovato: serve orderId come UUID oppure come numero PO-anno-######");
        }
        OrderDetailResponse order = purchaseOrderService.get(orderId, context.actor());
        List<Map<String, Object>> lines = new ArrayList<>();
        for (OrderLineResponse line : order.lines()) {
            if (lines.size() >= MAX_LINES) {
                break;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            put(row, "sku", line.sku());
            put(row, "description", shorten(line.description()));
            row.put("unitOfMeasure", line.unitOfMeasure().name());
            row.put("unitPrice", line.unitPrice());
            row.put("lineTotal", line.lineTotal());
            row.put("quantityOrdered", line.quantityOrdered());
            row.put("quantityReceived", line.quantityReceived());
            put(row, "leadTimeDays", line.leadTimeDays());
            lines.add(row);
        }
        List<Map<String, Object>> deliveries = new ArrayList<>();
        for (DeliverySummaryResponse delivery : deliveryService.list(orderId, context.actor())) {
            if (deliveries.size() >= MAX_CHILDREN) {
                break;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", delivery.id());
            put(row, "deliveredAt", when(delivery.deliveredAt()));
            row.put("lineCount", delivery.lineCount());
            row.put("totalQuantity", delivery.totalQuantity());
            put(row, "note", shorten(delivery.note()));
            deliveries.add(row);
            String deliveredAt = when(delivery.deliveredAt());
            context.cite(delivery.id(), "DELIVERY",
                    deliveredAt == null ? "Consegna" : "Consegna " + deliveredAt,
                    route("DELIVERY", delivery.id()));
        }
        List<Map<String, Object>> incidents = new ArrayList<>();
        for (IncidentSummaryResponse incident : incidentService.listOfOrder(orderId, context.actor())) {
            if (incidents.size() >= MAX_CHILDREN) {
                break;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", incident.id());
            row.put("type", incident.type().name());
            row.put("status", incident.status().name());
            put(row, "description", shorten(incident.description()));
            put(row, "resolvedAt", when(incident.resolvedAt()));
            incidents.add(row);
            context.cite(incident.id(), "INCIDENT", "Incidente " + incident.type().name(),
                    route("INCIDENT", incident.id()));
        }
        Map<String, Object> supplier = new LinkedHashMap<>();
        supplier.put("id", order.supplierId());
        supplier.put("name", order.supplierName());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", order.id());
        body.put("number", order.number());
        body.put("status", order.status().name());
        body.put("fulfillment", order.fulfillmentStatus().name());
        body.put("supplier", supplier);
        put(body, "rfqId", order.rfqId());
        put(body, "rfqNumber", order.rfqNumber());
        put(body, "offerId", order.offerId());
        put(body, "currency", order.currency());
        put(body, "subtotal", order.subtotal());
        put(body, "totalAmount", order.totalAmount());
        put(body, "approvedAt", when(order.approvedAt()));
        put(body, "rejectionReason", shorten(order.rejectionReason()));
        put(body, "cancelledAt", when(order.cancelledAt()));
        put(body, "createdAt", when(order.createdAt()));
        body.put("lines", lines);
        body.put("deliveries", deliveries);
        body.put("incidents", incidents);
        context.cite(order.id(), "ORDER", order.number(), route("ORDER", order.id()));
        context.cite(order.supplierId(), "SUPPLIER", order.supplierName(),
                route("SUPPLIER", order.supplierId()));
        context.cite(order.rfqId(), "RFQ", order.rfqNumber(), route("RFQ", order.rfqId()));
        context.cite(order.offerId(), "OFFER", "Offerta " + order.supplierName(),
                route("OFFER", order.offerId()));
        return json(body);
    }


    private String getRfq(JsonNode args, AssistantToolContext context) {
        UUID rfqId = resolveRfqId(args, context);
        if (rfqId == null) {
            return error("invalid_argument", "Richiesta non trovata: serve rfqId come UUID oppure"
                    + " come numero RFQ-anno-######");
        }
        RfqDetailResponse rfq = rfqService.get(rfqId, context.actor());
        List<Map<String, Object>> lines = new ArrayList<>();
        for (RfqLineResponse line : rfq.lines()) {
            if (lines.size() >= MAX_LINES) {
                break;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            put(row, "sku", line.sku());
            put(row, "product", shorten(line.productName()));
            row.put("unitOfMeasure", line.unitOfMeasure().name());
            row.put("quantity", line.quantity());
            put(row, "note", shorten(line.note()));
            lines.add(row);
        }
        List<Map<String, Object>> invited = new ArrayList<>();
        for (RfqInvitedSupplierResponse supplier : rfq.suppliers()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", supplier.supplierId());
            put(row, "name", supplier.supplierName());
            row.put("active", supplier.active());
            invited.add(row);
            context.cite(supplier.supplierId(), "SUPPLIER", supplier.supplierName(),
                    route("SUPPLIER", supplier.supplierId()));
        }
        List<Map<String, Object>> offers = new ArrayList<>();
        for (OfferSummaryResponse offer : offerService.list(rfqId, context.actor())) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", offer.id());
            put(row, "supplier", offer.supplierName());
            row.put("status", offer.status().name());
            row.put("total", offer.total());
            row.put("currency", offer.currency());
            put(row, "validUntil", when(offer.validUntil()));
            row.put("expired", offer.expired());
            offers.add(row);
            context.cite(offer.id(), "OFFER", "Offerta " + offer.supplierName(),
                    route("OFFER", offer.id()));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", rfq.id());
        body.put("number", rfq.number());
        put(body, "title", shorten(rfq.title()));
        putRfqState(body, rfq);
        body.put("lines", lines);
        body.put("suppliers", invited);
        body.put("offers", offers);
        Map<String, Object> comparison = null;
        try {
            comparison = comparison(rfqId, context);
        } catch (ApiException exception) {
            // Il confronto non è disponibile (per esempio nessuna offerta utilizzabile): il
            // dettaglio resta utile, il motivo viaggia con la risposta.
            body.put("comparisonError", exception.getMessage());
        }
        put(body, "comparison", comparison);
        context.cite(rfq.id(), "RFQ", rfq.number(), route("RFQ", rfq.id()));
        return json(body);
    }

    /** Stato e scadenze della richiesta nel dettaglio compatto. */
    private static void putRfqState(Map<String, Object> body, RfqDetailResponse rfq) {
        body.put("status", rfq.status().name());
        put(body, "dueDate", when(rfq.dueDate()));
        put(body, "sentAt", when(rfq.sentAt()));
        put(body, "closedAt", when(rfq.closedAt()));
        put(body, "cancelledAt", when(rfq.cancelledAt()));
        put(body, "awardedAt", when(rfq.awardedAt()));
    }

    /**
     * Matrice di confronto compatta: per ogni riga della richiesta i valori dichiarati da ciascuna
     * offerta. Il fornitore identifica la colonna (l'identificativo dell'offerta è già nell'elenco
     * delle offerte): così il payload resta corto.
     */
    private Map<String, Object> comparison(UUID rfqId, AssistantToolContext context) {
        OfferComparisonResponse matrix = offerService.comparison(rfqId, context.actor());
        Map<UUID, String> supplierOf = new LinkedHashMap<>();
        for (OfferComparisonResponse.ComparisonOffer offer : matrix.offers()) {
            supplierOf.put(offer.offerId(), offer.supplierName());
            context.cite(offer.offerId(), "OFFER", "Offerta " + offer.supplierName(),
                    route("OFFER", offer.offerId()));
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (OfferComparisonResponse.ComparisonLine line : matrix.lines()) {
            if (rows.size() >= MAX_LINES) {
                break;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            put(row, "sku", line.sku());
            row.put("quantity", line.quantity());
            List<Map<String, Object>> quotes = new ArrayList<>();
            for (OfferComparisonResponse.ComparisonQuote quote : line.quotes()) {
                Map<String, Object> cell = new LinkedHashMap<>();
                cell.put("supplier", supplierOf.getOrDefault(quote.offerId(), "?"));
                cell.put("unitPrice", quote.unitPrice());
                cell.put("lineTotal", quote.lineTotal());
                put(cell, "leadTimeDays", quote.leadTimeDays());
                quotes.add(cell);
            }
            row.put("quotes", quotes);
            rows.add(row);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        put(body, "currency", matrix.currency());
        body.put("lines", rows);
        return body;
    }


    private String getOffer(JsonNode args, AssistantToolContext context) {
        UUID offerId = uuid(args, "offerId");
        if (offerId == null) {
            return error("invalid_argument", "Serve offerId (UUID dell'offerta)");
        }
        OfferDetailResponse offer = offerService.get(offerId, context.actor());
        List<Map<String, Object>> lines = new ArrayList<>();
        for (OfferLineResponse line : offer.lines()) {
            if (lines.size() >= MAX_LINES) {
                break;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            put(row, "sku", line.sku());
            put(row, "product", shorten(line.productName()));
            row.put("quantity", line.quantity());
            row.put("unitPrice", line.unitPrice());
            row.put("lineTotal", line.lineTotal());
            put(row, "leadTimeDays", line.leadTimeDays());
            lines.add(row);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", offer.id());
        body.put("rfqId", offer.rfqId());
        put(body, "rfqNumber", offer.rfqNumber());
        put(body, "supplier", offer.supplierName());
        body.put("status", offer.status().name());
        putOfferState(body, offer);
        put(body, "note", shorten(offer.note()));
        body.put("lines", lines);
        context.cite(offer.id(), "OFFER", "Offerta " + offer.supplierName(),
                route("OFFER", offer.id()));
        context.cite(offer.rfqId(), "RFQ", offer.rfqNumber(), route("RFQ", offer.rfqId()));
        context.cite(offer.supplierId(), "SUPPLIER", offer.supplierName(),
                route("SUPPLIER", offer.supplierId()));
        return json(body);
    }

    /** Valori economici e di validità dell'offerta, nel dettaglio compatto. */
    private static void putOfferState(Map<String, Object> body, OfferDetailResponse offer) {
        body.put("total", offer.total());
        put(body, "currency", offer.currency());
        put(body, "validUntil", when(offer.validUntil()));
        body.put("expired", offer.expired());
        put(body, "submittedAt", when(offer.submittedAt()));
        put(body, "selectedAt", when(offer.selectedAt()));
        put(body, "rejectedAt", when(offer.rejectedAt()));
        put(body, "withdrawnAt", when(offer.withdrawnAt()));
        put(body, "source", offer.source() == null ? null : offer.source().name());
    }

    private String getSupplier(JsonNode args, AssistantToolContext context) {
        UUID supplierId = uuid(args, "supplierId");
        if (supplierId == null) {
            return error("invalid_argument", "Serve supplierId (UUID del fornitore)");
        }
        SupplierDetailResponse supplier = supplierService.get(supplierId);
        List<Map<String, Object>> contacts = new ArrayList<>();
        supplier.contacts().stream().limit(MAX_CHILDREN).forEach(contact -> {
            Map<String, Object> row = new LinkedHashMap<>();
            put(row, "fullName", shorten(contact.fullName()));
            put(row, "email", contact.email());
            put(row, "phone", contact.phone());
            put(row, "jobTitle", shorten(contact.jobTitle()));
            row.put("primary", contact.primaryContact());
            contacts.add(row);
        });
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", supplier.id());
        body.put("name", supplier.name());
        put(body, "vatNumber", supplier.vatNumber());
        put(body, "email", supplier.email());
        put(body, "phone", supplier.phone());
        put(body, "city", supplier.city());
        put(body, "countryCode", supplier.countryCode());
        body.put("active", supplier.active());
        body.put("contacts", contacts);
        context.cite(supplier.id(), "SUPPLIER", supplier.name(), route("SUPPLIER", supplier.id()));
        return json(body);
    }

    private String getProduct(JsonNode args, AssistantToolContext context) {
        UUID productId = uuid(args, "productId");
        if (productId == null) {
            return error("invalid_argument", "Serve productId (UUID del prodotto)");
        }
        ProductResponse product = productService.get(productId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", product.id());
        put(body, "sku", product.sku());
        put(body, "name", shorten(product.name()));
        put(body, "description", shorten(product.description()));
        body.put("unitOfMeasure", product.unitOfMeasure().name());
        body.put("active", product.active());
        context.cite(product.id(), "PRODUCT", product.name(), route("PRODUCT", product.id()));
        return json(body);
    }


    // --- KPI e incidenti ---

    private String listSupplierKpis(JsonNode args, AssistantToolContext context) {
        int limit = limit(args, MAX_LIST);
        LocalDate from = date(args, "from");
        LocalDate to = date(args, "to");
        Pageable pageable = PageRequest.of(0, limit, Sort.by(Sort.Direction.ASC, "supplierName"));
        PageResponse<SupplierReportResponse> page = reportService.list(from, to, pageable);
        List<Map<String, Object>> suppliers = new ArrayList<>();
        for (SupplierReportResponse report : page.content()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("supplierId", report.supplierId());
            row.put("supplierName", report.supplierName());
            put(row, "metrics", metrics(report.metrics()));
            suppliers.add(row);
            context.cite(report.supplierId(), "REPORT", report.supplierName(),
                    route("REPORT", report.supplierId()));
        }
        Map<String, Object> body = new LinkedHashMap<>();
        put(body, "from", when(from));
        put(body, "to", when(to));
        body.put("total", page.totalElements());
        body.put("suppliers", suppliers);
        return json(body);
    }

    private String getSupplierKpis(JsonNode args, AssistantToolContext context) {
        UUID supplierId = uuid(args, "supplierId");
        if (supplierId == null) {
            return error("invalid_argument", "Serve supplierId (UUID del fornitore)");
        }
        SupplierReportDetailResponse report = reportService.get(supplierId, date(args, "from"),
                date(args, "to"));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("supplierId", report.supplierId());
        body.put("supplierName", report.supplierName());
        put(body, "from", when(report.from()));
        put(body, "to", when(report.to()));
        put(body, "metrics", metrics(report.metrics()));
        put(body, "counts", counts(report.counts()));
        context.cite(report.supplierId(), "REPORT", report.supplierName(),
                route("REPORT", report.supplierId()));
        return json(body);
    }

    /**
     * Le quattro metriche nella forma più corta possibile. Un valore {@code null} resta
     * {@code null}: è "nessun dato nel periodo" e il modello deve poterlo dire, non leggerlo come
     * zero (le regole del digest glielo ricordano).
     */
    private static Map<String, Object> metrics(SupplierMetricsResponse metrics) {
        if (metrics == null) {
            return null;
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("onTimeDeliveryRate", metrics.onTimeDeliveryRate().value());
        row.put("fillRate", metrics.fillRate().value());
        row.put("averageLeadTimeDays", metrics.averageLeadTimeDays().value());
        row.put("incidentRate", metrics.incidentRate().value());
        return row;
    }

    private static Map<String, Object> counts(ReportCountsResponse counts) {
        if (counts == null) {
            return null;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("approvedOrders", counts.approvedOrders());
        body.put("completedOrders", counts.completedOrders());
        body.put("deliveredOrders", counts.deliveredOrders());
        body.put("deliveredOrderLines", counts.deliveredOrderLines());
        body.put("openIncidents", counts.openIncidents());
        Map<String, Object> byType = new LinkedHashMap<>();
        counts.incidentsByType().forEach((type, total) -> byType.put(type.name(), total));
        body.put("incidentsByType", byType);
        return body;
    }

    private String getIncident(JsonNode args, AssistantToolContext context) {
        UUID incidentId = uuid(args, "incidentId");
        if (incidentId == null) {
            return error("invalid_argument", "Serve incidentId (UUID dell'incidente)");
        }
        IncidentDetailResponse incident = incidentService.get(incidentId, context.actor());
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", incident.id());
        body.put("orderId", incident.orderId());
        put(body, "orderNumber", incident.orderNumber());
        row(body, incident);
        put(body, "resolutionNote", shorten(incident.resolutionNote()));
        put(body, "deliveryId", incident.deliveryId() == null ? null : incident.deliveryId().toString());
        context.cite(incident.id(), "INCIDENT", "Incidente " + incident.type().name(),
                route("INCIDENT", incident.id()));
        context.cite(incident.orderId(), "ORDER", incident.orderNumber(),
                route("ORDER", incident.orderId()));
        return json(body);
    }

    /** Tipo, stato e date dell'incidente nel dettaglio compatto. */
    private static void row(Map<String, Object> body, IncidentDetailResponse incident) {
        body.put("type", incident.type().name());
        body.put("status", incident.status().name());
        put(body, "description", shorten(incident.description()));
        put(body, "openedAt", when(incident.openedAt()));
        put(body, "resolvedAt", when(incident.resolvedAt()));
    }


    // --- Utilità comuni ---

    private String json(Object body) {
        return jsonMapper.writeValueAsString(body);
    }

    /** Risposta d'errore per il modello: codice stabile e spiegazione breve. */
    private String error(String code, String detail) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", code);
        put(body, "detail", shorten(detail));
        return json(body);
    }

    private static JsonNode field(JsonNode args, String name) {
        return args == null ? null : args.get(name);
    }

    private static String text(JsonNode args, String name) {
        JsonNode value = field(args, name);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asString();
        return text == null || text.isBlank() ? null : text.strip();
    }

    private static int limit(JsonNode args, int fallback) {
        JsonNode value = field(args, "limit");
        if (value == null || !value.isNumber()) {
            return fallback;
        }
        return Math.max(1, Math.min(MAX_LIST + 12, value.asInt()));
    }

    private static UUID uuid(JsonNode args, String name) {
        String raw = text(args, name);
        return raw == null ? null : parseUuid(raw);
    }

    private static UUID parseUuid(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /**
     * Ordine per UUID oppure per numero leggibile ({@code PO-anno-######}).
     *
     * <p>I modelli piccoli usano spesso il numero che leggono nelle risposte («PO-2026-000001»)
     * invece dell'identificativo: accettarlo evita un giro a vuoto. La ricerca passa dal service con
     * l'attore, quindi un ordine fuori ambito non si trova comunque.</p>
     */
    private UUID resolveOrderId(JsonNode args, AssistantToolContext context) {
        String raw = text(args, "orderId");
        if (raw == null) {
            return null;
        }
        UUID id = parseUuid(raw);
        if (id != null) {
            return id;
        }
        Pageable pageable = PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt"));
        return purchaseOrderService.list(pageable, raw, null, context.actor()).content().stream()
                .filter(order -> order.number().equalsIgnoreCase(raw))
                .map(OrderSummaryResponse::id)
                .findFirst()
                .orElse(null);
    }

    /** Richiesta di offerta per UUID oppure per numero leggibile ({@code RFQ-anno-######}). */
    private UUID resolveRfqId(JsonNode args, AssistantToolContext context) {
        String raw = text(args, "rfqId");
        if (raw == null) {
            return null;
        }
        UUID id = parseUuid(raw);
        if (id != null) {
            return id;
        }
        Pageable pageable = PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt"));
        return rfqService.list(pageable, raw, null, context.actor()).content().stream()
                .filter(rfq -> rfq.number().equalsIgnoreCase(raw))
                .map(RfqResponse::id)
                .findFirst()
                .orElse(null);
    }

    /**
     * Sezioni della ricerca: accetta l'array JSON oppure una stringa con i nomi separati da
     * virgola. Un nome sconosciuto lo rifiuta il service di ricerca, che conosce l'elenco.
     */
    private static List<String> types(JsonNode args) {
        JsonNode value = field(args, "types");
        if (value == null || value.isNull()) {
            return List.of();
        }
        List<String> types = new ArrayList<>();
        if (value.isArray()) {
            for (JsonNode item : value) {
                types.add(item.asString());
            }
        } else {
            types.add(value.asString());
        }
        return types;
    }

    private static <E extends Enum<E>> E enumArg(JsonNode args, String name, Class<E> type) {
        String raw = text(args, name);
        if (raw == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, raw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new InvalidRequestException(name, "Valore non valido per " + name + ": " + raw);
        }
    }

    private static LocalDate date(JsonNode args, String name) {
        String raw = text(args, name);
        if (raw == null) {
            return null;
        }
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException exception) {
            throw new InvalidRequestException(name, "Data non valida (formato atteso AAAA-MM-GG)");
        }
    }

    /** Inserisce il campo solo se valorizzato: i {@code null} non consumano token. */
    private static void put(Map<String, Object> body, String key, Object value) {
        if (value != null) {
            body.put(key, value);
        }
    }

    /** Testo su una riga, accorciato: le descrizioni libere non devono gonfiare il payload. */
    private static String shorten(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value.strip().replaceAll("\\s+", " ");
        return cleaned.length() <= MAX_TEXT ? cleaned : cleaned.substring(0, MAX_TEXT - 1) + "…";
    }

    /** Istante in ISO-8601 al secondo: leggibile dal modello e corto. */
    private static String when(Instant instant) {
        return instant == null ? null : instant.truncatedTo(ChronoUnit.SECONDS).toString();
    }

    private static String when(LocalDate date) {
        return date == null ? null : date.toString();
    }

    /** Rotta dell'interfaccia che apre il dettaglio del documento. */
    static String route(String type, UUID id) {
        return switch (type) {
            case "SUPPLIER" -> "/suppliers/" + id;
            case "PRODUCT" -> "/products/" + id;
            case "RFQ" -> "/rfqs/" + id;
            case "OFFER" -> "/offers/" + id;
            case "ORDER" -> "/orders/" + id;
            case "DELIVERY" -> "/deliveries/" + id;
            case "INCIDENT" -> "/incidents/" + id;
            case "REPORT" -> "/reports/" + id;
            default -> throw new IllegalStateException("Tipo senza rotta nell'interfaccia: " + type);
        };
    }
}

