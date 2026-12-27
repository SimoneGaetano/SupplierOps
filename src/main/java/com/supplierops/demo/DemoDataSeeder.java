package com.supplierops.demo;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import com.supplierops.catalog.dto.CreateProductRequest;
import com.supplierops.catalog.dto.ProductResponse;
import com.supplierops.catalog.repository.ProductRepository;
import com.supplierops.catalog.service.ProductService;
import com.supplierops.common.security.CurrentActor;
import com.supplierops.common.time.BusinessClock;
import com.supplierops.delivery.domain.Delivery;
import com.supplierops.delivery.dto.CreateDeliveryRequest;
import com.supplierops.delivery.dto.DeliveryDetailResponse;
import com.supplierops.delivery.dto.DeliveryLineRequest;
import com.supplierops.delivery.repository.DeliveryRepository;
import com.supplierops.delivery.service.DeliveryService;
import com.supplierops.incident.domain.Incident;
import com.supplierops.incident.dto.CreateIncidentRequest;
import com.supplierops.incident.dto.IncidentDetailResponse;
import com.supplierops.incident.repository.IncidentRepository;
import com.supplierops.incident.service.IncidentService;
import com.supplierops.offer.domain.Offer;
import com.supplierops.offer.domain.OfferStatus;
import com.supplierops.offer.dto.CreateOfferRequest;
import com.supplierops.offer.dto.OfferDetailResponse;
import com.supplierops.offer.dto.OfferLineRequest;
import com.supplierops.offer.dto.ReplaceOfferLinesRequest;
import com.supplierops.offer.repository.OfferRepository;
import com.supplierops.offer.service.OfferService;
import com.supplierops.order.domain.OrderStatus;
import com.supplierops.order.domain.PurchaseOrder;
import com.supplierops.order.dto.CreateOrderRequest;
import com.supplierops.order.dto.OrderDetailResponse;
import com.supplierops.order.dto.OrderLineResponse;
import com.supplierops.order.repository.PurchaseOrderRepository;
import com.supplierops.order.service.PurchaseOrderService;
import com.supplierops.rfq.domain.Rfq;
import com.supplierops.rfq.domain.RfqStatus;
import com.supplierops.rfq.dto.CreateRfqRequest;
import com.supplierops.rfq.dto.RfqDetailResponse;
import com.supplierops.rfq.dto.RfqLineRequest;
import com.supplierops.rfq.dto.RfqLineResponse;
import com.supplierops.rfq.repository.RfqRepository;
import com.supplierops.rfq.service.RfqService;
import com.supplierops.supplier.domain.Supplier;
import com.supplierops.supplier.dto.CreateSupplierRequest;
import com.supplierops.supplier.dto.SupplierResponse;
import com.supplierops.supplier.repository.SupplierRepository;
import com.supplierops.supplier.service.SupplierService;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;
import com.supplierops.user.dto.CreateUserRequest;
import com.supplierops.user.dto.UserResponse;
import com.supplierops.user.repository.AppUserRepository;
import com.supplierops.user.service.UserService;

/**
 * Crea un insieme di dati dimostrativi coerente, passando dai service di dominio.
 *
 * <p>Il seeder è attivo solo con {@code SUPPLIEROPS_DEMO_SEED=true} e gira dopo il bootstrap
 * dell'amministratore. Scrive sempre attraverso i casi d'uso applicativi — mai con SQL o con i
 * repository di scrittura — così un ordine approvato, una consegna parziale e un incidente
 * rispettano le stesse regole di un'operazione fatta via API.</p>
 *
 * <p><strong>Idempotenza.</strong> Ogni entità si riconosce da una chiave stabile: utenti per email,
 * fornitori per partita IVA, prodotti per SKU, richiesta di offerta per titolo marcatore, offerta
 * per coppia (richiesta, fornitore), ordine per offerta, consegna e incidente per ordine. Una
 * seconda esecuzione salta ciò che esiste e porta a termine solo i passaggi mancanti: non crea
 * duplicati e lo registra con una riga di log per entità.</p>
 *
 * <p>Il seeder è infrastruttura, non un modulo di dominio: usa i repository solo per le verifiche di
 * esistenza in lettura e delega ogni scrittura ai service. Non stampa mai password o token.</p>
 */
@Component
@Order(10)
@ConditionalOnProperty(prefix = "supplierops.demo", name = "seed", havingValue = "true")
@EnableConfigurationProperties(DemoSeedProperties.class)
public class DemoDataSeeder implements ApplicationRunner {


    private static final Logger LOGGER = LoggerFactory.getLogger(DemoDataSeeder.class);

    /**
     * Password delle utenze finte. È pubblicata nel README perché protegge solo dati inventati:
     * non è un segreto e non deve mai essere riusata altrove.
     */
    static final String DEFAULT_DEMO_PASSWORD = "Demo-Password-2026!";

    private static final String PM_ONE_EMAIL = "pm1@demo.supplierops.example";
    private static final String PM_TWO_EMAIL = "pm2@demo.supplierops.example";
    private static final String BUYER_EMAIL = "buyer@demo.supplierops.example";
    private static final String VIEWER_EMAIL = "viewer@demo.supplierops.example";

    private static final String SUPPLIER_ONE_VAT = "IT11111111111";
    private static final String SUPPLIER_TWO_VAT = "IT22222222222";
    private static final String SUPPLIER_THREE_VAT = "IT33333333333";

    private static final String PRODUCT_ONE_SKU = "DEMO-001";
    private static final String PRODUCT_TWO_SKU = "DEMO-002";
    private static final String PRODUCT_THREE_SKU = "DEMO-003";
    private static final String PRODUCT_FOUR_SKU = "DEMO-004";

    private static final String DEMO_RFQ_TITLE = "[DEMO] Fornitura officina - dicembre 2026";
    static final String DEMO_INTAKE_RFQ_TITLE = "[DEMO] Intake da documento - richiesta dedicata";
    /**
     * Scadenza fissa della richiesta dedicata all'intake. Da {@code SENT} in poi la scadenza è
     * immutabile: una RFQ inviata non si modifica più, quindi il seeder non la rinnova e la data è
     * lontana per coprire la vita della demo. Un database azzerato dopo il 2030 va rigenerato
     * insieme ai campioni.
     */
    static final LocalDate DEMO_INTAKE_RFQ_DUE_DATE = LocalDate.of(2030, 12, 31);
    private static final String DEMO_INCIDENT_DESCRIPTION =
            "Consegna parziale: metà delle quantità ordinate non è ancora arrivata.";

    private static final BigDecimal HALF = new BigDecimal("0.5");

    private final UserService userService;
    private final SupplierService supplierService;
    private final ProductService productService;
    private final RfqService rfqService;
    private final OfferService offerService;
    private final PurchaseOrderService purchaseOrderService;
    private final DeliveryService deliveryService;
    private final IncidentService incidentService;

    private final AppUserRepository userRepository;
    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final RfqRepository rfqRepository;
    private final OfferRepository offerRepository;
    private final PurchaseOrderRepository orderRepository;
    private final DeliveryRepository deliveryRepository;
    private final IncidentRepository incidentRepository;

    private final DemoSeedProperties properties;
    private final Clock clock;
    private final BusinessClock businessClock;

    public DemoDataSeeder(UserService userService,
                          SupplierService supplierService,
                          ProductService productService,
                          RfqService rfqService,
                          OfferService offerService,
                          PurchaseOrderService purchaseOrderService,
                          DeliveryService deliveryService,
                          IncidentService incidentService,
                          AppUserRepository userRepository,
                          SupplierRepository supplierRepository,
                          ProductRepository productRepository,
                          RfqRepository rfqRepository,
                          OfferRepository offerRepository,
                          PurchaseOrderRepository orderRepository,
                          DeliveryRepository deliveryRepository,
                          IncidentRepository incidentRepository,
                          DemoSeedProperties properties,
                          Clock clock,
                          BusinessClock businessClock) {
        this.userService = userService;
        this.supplierService = supplierService;
        this.productService = productService;
        this.rfqService = rfqService;
        this.offerService = offerService;
        this.purchaseOrderService = purchaseOrderService;
        this.deliveryService = deliveryService;
        this.incidentService = incidentService;
        this.userRepository = userRepository;
        this.supplierRepository = supplierRepository;
        this.productRepository = productRepository;
        this.rfqRepository = rfqRepository;
        this.offerRepository = offerRepository;
        this.orderRepository = orderRepository;
        this.deliveryRepository = deliveryRepository;
        this.incidentRepository = incidentRepository;
        this.properties = properties;
        this.clock = clock;
        this.businessClock = businessClock;
    }

    @Override
    public void run(ApplicationArguments args) {
        LOGGER.info("demo_seed outcome=starting");
        DemoUsers users = ensureUsers();
        DemoCatalogue catalogue = ensureCatalogue(users);
        DemoRfq rfq = ensureRfq(users, catalogue);
        ensureIntakeRfq(users, catalogue);
        DemoOffers offers = ensureOffers(users, rfq, catalogue);
        UUID selectedOfferId = ensureSelection(users, rfq, offers);
        DemoOrder order = ensureOrder(users, selectedOfferId);
        DemoDelivery delivery = ensurePartialDelivery(users, order);
        ensureOpenIncident(users, delivery);
        LOGGER.info("demo_seed outcome=completed");
    }


    private DemoUsers ensureUsers() {
        String password = demoPassword();
        UUID pmOne = ensureUser(PM_ONE_EMAIL, "Paola Manager", UserRole.PROCUREMENT_MANAGER, password);
        UUID pmTwo = ensureUser(PM_TWO_EMAIL, "Marco Manager", UserRole.PROCUREMENT_MANAGER, password);
        UUID buyer = ensureUser(BUYER_EMAIL, "Beatrice Buyer", UserRole.BUYER, password);
        UUID viewer = ensureUser(VIEWER_EMAIL, "Vittorio Viewer", UserRole.VIEWER, password);
        return new DemoUsers(pmOne, pmTwo, buyer, viewer);
    }

    private UUID ensureUser(String email, String fullName, UserRole role, String password) {
        Optional<AppUser> existing = userRepository.findByEmailIgnoreCase(email);
        if (existing.isPresent()) {
            UUID id = existing.get().getId();
            logSkipped("user", email, id);
            return id;
        }
        UserResponse created = userService.create(
                new CreateUserRequest(email, fullName, password, Set.of(role)));
        logCreated("user", email, created.id());
        return created.id();
    }

    private DemoCatalogue ensureCatalogue(DemoUsers users) {
        CurrentActor buyer = actor(users.buyer(), UserRole.BUYER);
        UUID supplierOne = as(buyer, () -> ensureSupplier("Officina Meccanica Alfa S.r.l.",
                SUPPLIER_ONE_VAT, "acquisti@alfa.example", "Torino"));
        UUID supplierTwo = as(buyer, () -> ensureSupplier("Metalli Beta S.p.A.",
                SUPPLIER_TWO_VAT, "vendite@beta.example", "Brescia"));
        UUID supplierThree = as(buyer, () -> ensureSupplier("Forniture Gamma S.r.l.",
                SUPPLIER_THREE_VAT, "ordini@gamma.example", "Bologna"));

        UUID productOne = as(buyer, () -> ensureProduct(PRODUCT_ONE_SKU, "Viti M8 zincate",
                "Confezione da 100 viti per officina", "PIECE"));
        UUID productTwo = as(buyer, () -> ensureProduct(PRODUCT_TWO_SKU, "Acciaio in barre",
                "Barre di acciaio al carbonio", "KG"));
        UUID productThree = as(buyer, () -> ensureProduct(PRODUCT_THREE_SKU, "Guanti da officina",
                "Guanti protettivi taglia L", "BOX"));
        UUID productFour = as(buyer, () -> ensureProduct(PRODUCT_FOUR_SKU, "Nastro isolante",
                "Nastro isolante per impianti elettrici", "PACK"));

        return new DemoCatalogue(supplierOne, supplierTwo, supplierThree,
                productOne, productTwo, productThree, productFour);
    }

    private UUID ensureSupplier(String name, String vatNumber, String email, String city) {
        Optional<Supplier> existing = supplierRepository.findByVatNumber(vatNumber);
        if (existing.isPresent()) {
            UUID id = existing.get().getId();
            logSkipped("supplier", vatNumber, id);
            return id;
        }
        SupplierResponse created = supplierService.create(new CreateSupplierRequest(
                name, vatNumber, email, null, null, city, null, "IT"));
        logCreated("supplier", vatNumber, created.id());
        return created.id();
    }

    private UUID ensureProduct(String sku, String name, String description, String unitOfMeasure) {
        Optional<com.supplierops.catalog.domain.Product> existing = productRepository.findBySkuIgnoreCase(sku);
        if (existing.isPresent()) {
            UUID id = existing.get().getId();
            logSkipped("product", sku, id);
            return id;
        }
        ProductResponse created = productService.create(
                new CreateProductRequest(sku, name, description, unitOfMeasure));
        logCreated("product", sku, created.id());
        return created.id();
    }


    private DemoRfq ensureRfq(DemoUsers users, DemoCatalogue catalogue) {
        CurrentActor buyer = actor(users.buyer(), UserRole.BUYER);
        Optional<Rfq> existing = rfqRepository.findFirstByTitleIgnoreCase(DEMO_RFQ_TITLE);
        if (existing.isPresent()) {
            Rfq rfq = existing.get();
            logSkipped("rfq", rfq.getNumber(), rfq.getId());
            RfqDetailResponse detail = rfqService.get(rfq.getId(), buyer);
            if (detail.status() == RfqStatus.DRAFT) {
                detail = as(buyer, () -> rfqService.send(rfq.getId(), buyer));
                logCreated("rfq_send", detail.number(), detail.id());
            }
            if (detail.status() == RfqStatus.CANCELLED) {
                throw new IllegalStateException("La richiesta demo " + detail.number()
                        + " è annullata: eliminare il database e riavviare con il seed attivo");
            }
            return new DemoRfq(detail.id(), detail.number(), detail.lines(), detail.status());
        }

        List<RfqLineRequest> lines = List.of(
                new RfqLineRequest(catalogue.productOne(), new BigDecimal("100"),
                        "Viti per assemblaggio"),
                new RfqLineRequest(catalogue.productTwo(), new BigDecimal("50"), null),
                new RfqLineRequest(catalogue.productThree(), new BigDecimal("20"), null),
                new RfqLineRequest(catalogue.productFour(), new BigDecimal("10"), null));
        CreateRfqRequest request = new CreateRfqRequest(DEMO_RFQ_TITLE,
                "Richiesta dimostrativa con quattro prodotti e tre fornitori invitati.",
                today().plusDays(14), lines,
                List.of(catalogue.supplierOne(), catalogue.supplierTwo(), catalogue.supplierThree()));

        RfqDetailResponse created = as(buyer, () -> rfqService.create(request, buyer));
        logCreated("rfq", created.number(), created.id());
        RfqDetailResponse sent = as(buyer, () -> rfqService.send(created.id(), buyer));
        logCreated("rfq_send", sent.number(), sent.id());
        return new DemoRfq(sent.id(), sent.number(), sent.lines(), sent.status());
    }

    /**
     * Crea una volta sola la richiesta di offerta dedicata ai cinque campioni dell'intake.
     *
     * <p>I campioni citano {@code RFQ-2026-000002} (su database vuoto: la prima richiesta del
     * seeder prende il progressivo 1, questa il 2), hanno righe {@code DEMO-001}…{@code DEMO-004} e
     * i tre fornitori invitati, e validità 31/12/2030. La richiesta nasce {@code SENT} con la
     * scadenza lontana e da lì non si modifica più: la scadenza non si rinnova. Se una
     * seconda esecuzione la trova in uno stato che non accetta offerte, il seeder si ferma e chiede
     * di azzerare il database demo invece di mutarla in silenzio.</p>
     */
    private void ensureIntakeRfq(DemoUsers users, DemoCatalogue catalogue) {
        CurrentActor buyer = actor(users.buyer(), UserRole.BUYER);
        Optional<Rfq> existing = rfqRepository.findFirstByTitleIgnoreCase(DEMO_INTAKE_RFQ_TITLE);
        if (existing.isPresent()) {
            Rfq rfq = existing.get();
            logSkipped("rfq_intake", rfq.getNumber(), rfq.getId());
            RfqDetailResponse detail = rfqService.get(rfq.getId(), buyer);
            if (detail.status() == RfqStatus.DRAFT) {
                detail = as(buyer, () -> rfqService.send(rfq.getId(), buyer));
                logCreated("rfq_intake_send", detail.number(), detail.id());
            }
            if (detail.status() == RfqStatus.CANCELLED) {
                throw new IllegalStateException("La richiesta dedicata all'intake "
                        + detail.number() + " è annullata: azzerare il database demo e riavviare"
                        + " con il seed attivo");
            }
            if (detail.dueDate() != null && detail.dueDate().isBefore(today())) {
                throw new IllegalStateException("La richiesta dedicata all'intake "
                        + detail.number() + " è scaduta il " + detail.dueDate()
                        + ": azzerare il database demo e riavviare con il seed attivo");
            }
            if (detail.status() != RfqStatus.SENT) {
                throw new IllegalStateException("La richiesta dedicata all'intake "
                        + detail.number() + " è in stato " + detail.status()
                        + ": azzerare il database demo e riavviare con il seed attivo");
            }
            return;
        }

        List<RfqLineRequest> lines = List.of(
                new RfqLineRequest(catalogue.productOne(), new BigDecimal("100"),
                        "Viti per assemblaggio"),
                new RfqLineRequest(catalogue.productTwo(), new BigDecimal("50"), null),
                new RfqLineRequest(catalogue.productThree(), new BigDecimal("20"), null),
                new RfqLineRequest(catalogue.productFour(), new BigDecimal("10"), null));
        CreateRfqRequest request = new CreateRfqRequest(DEMO_INTAKE_RFQ_TITLE,
                "Richiesta dedicata ai cinque PDF di esempio dell'intake: quattro prodotti e tre"
                        + " fornitori invitati, scadenza 31/12/2030.",
                DEMO_INTAKE_RFQ_DUE_DATE, lines,
                List.of(catalogue.supplierOne(), catalogue.supplierTwo(), catalogue.supplierThree()));

        RfqDetailResponse created = as(buyer, () -> rfqService.create(request, buyer));
        logCreated("rfq_intake", created.number(), created.id());
        RfqDetailResponse sent = as(buyer, () -> rfqService.send(created.id(), buyer));
        logCreated("rfq_intake_send", sent.number(), sent.id());
    }

    private DemoOffers ensureOffers(DemoUsers users, DemoRfq rfq, DemoCatalogue catalogue) {
        CurrentActor buyer = actor(users.buyer(), UserRole.BUYER);
        UUID firstOfferId = ensureOffer(buyer, rfq, catalogue.supplierOne(),
                firstSupplierPrices(catalogue), 10);
        UUID secondOfferId = ensureOffer(buyer, rfq, catalogue.supplierTwo(),
                secondSupplierPrices(catalogue), 5);
        return new DemoOffers(firstOfferId, secondOfferId);
    }

    private UUID ensureOffer(CurrentActor buyer, DemoRfq rfq, UUID supplierId,
                             Map<UUID, BigDecimal> prices, int leadTimeDays) {
        Optional<Offer> existing = offerRepository.findByRfqIdWithSupplier(rfq.id()).stream()
                .filter(offer -> offer.getSupplier().getId().equals(supplierId))
                .findFirst();
        if (existing.isPresent()) {
            Offer offer = existing.get();
            logSkipped("offer", supplierId.toString(), offer.getId());
            if (offer.getStatus() == OfferStatus.DRAFT) {
                OfferDetailResponse submitted = as(buyer, () -> {
                    offerService.replaceLines(offer.getId(),
                            new ReplaceOfferLinesRequest(offerLines(rfq.lines(), prices, leadTimeDays)),
                            buyer);
                    return offerService.submit(offer.getId(), buyer);
                });
                logCreated("offer_submit", supplierId.toString(), submitted.id());
            }
            return offer.getId();
        }
        if (rfq.status() != RfqStatus.SENT) {
            throw new IllegalStateException("La richiesta demo " + rfq.number()
                    + " non è nello stato SENT: impossibile registrare nuove offerte");
        }
        OfferDetailResponse created = as(buyer, () -> offerService.create(rfq.id(),
                new CreateOfferRequest(supplierId, "EUR", today().plusDays(30),
                        "Offerta dimostrativa"), buyer));
        logCreated("offer", supplierId.toString(), created.id());
        asVoid(buyer, () -> offerService.replaceLines(created.id(),
                new ReplaceOfferLinesRequest(offerLines(rfq.lines(), prices, leadTimeDays)), buyer));
        OfferDetailResponse submitted = as(buyer, () -> offerService.submit(created.id(), buyer));
        logCreated("offer_submit", supplierId.toString(), submitted.id());
        return submitted.id();
    }

    private static List<OfferLineRequest> offerLines(List<RfqLineResponse> rfqLines,
                                                     Map<UUID, BigDecimal> prices, int leadTimeDays) {
        return rfqLines.stream()
                .map(line -> new OfferLineRequest(line.id(), prices.get(line.productId()),
                        leadTimeDays, null))
                .toList();
    }

    private static Map<UUID, BigDecimal> firstSupplierPrices(DemoCatalogue catalogue) {
        return Map.of(
                catalogue.productOne(), new BigDecimal("1.1000"),
                catalogue.productTwo(), new BigDecimal("8.0000"),
                catalogue.productThree(), new BigDecimal("3.5000"),
                catalogue.productFour(), new BigDecimal("14.0000"));
    }

    private static Map<UUID, BigDecimal> secondSupplierPrices(DemoCatalogue catalogue) {
        return Map.of(
                catalogue.productOne(), new BigDecimal("1.3500"),
                catalogue.productTwo(), new BigDecimal("8.1000"),
                catalogue.productThree(), new BigDecimal("3.9000"),
                catalogue.productFour(), new BigDecimal("14.5000"));
    }


    private UUID ensureSelection(DemoUsers users, DemoRfq rfq, DemoOffers offers) {
        CurrentActor buyer = actor(users.buyer(), UserRole.BUYER);
        RfqDetailResponse detail = rfqService.get(rfq.id(), buyer);
        if (detail.status() != RfqStatus.AWARDED) {
            if (detail.status() != RfqStatus.SENT && detail.status() != RfqStatus.CLOSED) {
                throw new IllegalStateException("La richiesta demo " + detail.number()
                        + " non è aggiudicabile nello stato " + detail.status());
            }
            asVoid(buyer, () -> offerService.select(rfq.id(), offers.firstOfferId(), buyer));
            logCreated("rfq_selection", detail.number(), detail.id());
        } else {
            logSkipped("rfq_selection", detail.number(), detail.id());
        }
        return offerRepository.findByRfqIdWithSupplier(rfq.id()).stream()
                .filter(offer -> offer.getStatus() == OfferStatus.SELECTED)
                .map(Offer::getId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("La richiesta demo " + rfq.number()
                        + " è AWARDED ma non ha un'offerta selezionata"));
    }

    private DemoOrder ensureOrder(DemoUsers users, UUID selectedOfferId) {
        CurrentActor buyer = actor(users.buyer(), UserRole.BUYER);
        CurrentActor approver = actor(users.pmOne(), UserRole.PROCUREMENT_MANAGER);
        Optional<PurchaseOrder> existing = orderRepository.findByOfferId(selectedOfferId);
        UUID orderId;
        if (existing.isPresent()) {
            orderId = existing.get().getId();
            logSkipped("order", existing.get().getNumber(), orderId);
        } else {
            OrderDetailResponse created = as(buyer, () -> purchaseOrderService.create(
                    new CreateOrderRequest(selectedOfferId, null, null), buyer));
            orderId = created.id();
            logCreated("order", created.number(), orderId);
        }

        OrderDetailResponse detail = purchaseOrderService.get(orderId, buyer);
        if (detail.status() == OrderStatus.DRAFT) {
            asVoid(buyer, () -> purchaseOrderService.submit(orderId, buyer));
            logCreated("order_submit", detail.number(), orderId);
            detail = purchaseOrderService.get(orderId, buyer);
        }
        if (detail.status() == OrderStatus.PENDING_APPROVAL) {
            detail = as(approver, () -> purchaseOrderService.approve(orderId, approver));
            logCreated("order_approve", detail.number(), orderId);
        }
        if (detail.status() != OrderStatus.APPROVED) {
            throw new IllegalStateException("L'ordine demo " + detail.number()
                    + " non è approvato (stato " + detail.status() + ")");
        }
        return new DemoOrder(detail.id(), detail.number(), detail.lines());
    }

    private DemoDelivery ensurePartialDelivery(DemoUsers users, DemoOrder order) {
        CurrentActor buyer = actor(users.buyer(), UserRole.BUYER);
        List<Delivery> existing = deliveryRepository.findByOrderForActor(order.id(), null);
        if (!existing.isEmpty()) {
            Delivery delivery = existing.get(0);
            logSkipped("delivery", order.number(), delivery.getId());
            return new DemoDelivery(order.id(), delivery.getId());
        }
        List<DeliveryLineRequest> lines = order.lines().stream()
                .map(line -> new DeliveryLineRequest(line.id(),
                        line.quantityOrdered().multiply(HALF), "Consegna parziale demo"))
                .toList();
        DeliveryDetailResponse created = as(buyer, () -> deliveryService.create(order.id(),
                new CreateDeliveryRequest(lines, "Prima consegna parziale (demo)"), buyer));
        logCreated("delivery", order.number(), created.id());
        return new DemoDelivery(order.id(), created.id());
    }

    private void ensureOpenIncident(DemoUsers users, DemoDelivery delivery) {
        CurrentActor buyer = actor(users.buyer(), UserRole.BUYER);
        Optional<Incident> existing = incidentRepository
                .findByOrderForActor(delivery.orderId(), null).stream()
                .filter(incident -> DEMO_INCIDENT_DESCRIPTION.equals(incident.getDescription()))
                .findFirst();
        if (existing.isPresent()) {
            logSkipped("incident", "short-quantity", existing.get().getId());
            return;
        }
        IncidentDetailResponse created = as(buyer, () -> incidentService.create(delivery.orderId(),
                new CreateIncidentRequest("SHORT_QUANTITY", DEMO_INCIDENT_DESCRIPTION,
                        delivery.deliveryId(), null), buyer));
        logCreated("incident", "short-quantity", created.id());
    }


    /**
     * Esegue un'operazione con l'attore indicato nel {@code SecurityContext}.
     *
     * <p>Le colonne di audit {@code created_by}/{@code updated_by} non arrivano dal parametro
     * {@link CurrentActor} dei service: le valorizza Spring Data JPA leggendo il {@code sub} del JWT
     * autenticato. Il seeder gira fuori da una richiesta HTTP, quindi senza questo passaggio i
     * documenti nascerebbero con {@code created_by} nullo e l'ambito "record propri" del buyer non
     * li troverebbe più. Il token è costruito in memoria e non viene firmato né loggato: serve solo
     * a rendere il contesto coerente con quello di una richiesta vera.</p>
     */
    private <T> T as(CurrentActor actor, java.util.function.Supplier<T> action) {
        Authentication previous = SecurityContextHolder.getContext().getAuthentication();
        SecurityContextHolder.getContext().setAuthentication(authenticationOf(actor));
        try {
            return action.get();
        } finally {
            if (previous == null) {
                SecurityContextHolder.clearContext();
            } else {
                SecurityContextHolder.getContext().setAuthentication(previous);
            }
        }
    }

    private void asVoid(CurrentActor actor, Runnable action) {
        as(actor, () -> {
            action.run();
            return null;
        });
    }

    private Authentication authenticationOf(CurrentActor actor) {
        Instant now = Instant.now(clock);
        Jwt jwt = Jwt.withTokenValue("demo-seed")
                .header("alg", "none")
                .subject(actor.id().toString())
                .claim("roles", List.copyOf(actor.roles()))
                .issuedAt(now)
                .expiresAt(now.plusSeconds(60))
                .build();
        // Il costruttore a un argomento non marca l'autenticazione come "authenticated":
        // serve la variante con le authorities, altrimenti l'auditor resta vuoto.
        return new JwtAuthenticationToken(jwt, List.of());
    }

    private String demoPassword() {
        String configured = properties.password();
        return configured == null || configured.isBlank() ? DEFAULT_DEMO_PASSWORD : configured;
    }

    private LocalDate today() {
        return businessClock.today();
    }

    private static CurrentActor actor(UUID id, UserRole... roles) {
        Set<String> names = Arrays.stream(roles)
                .map(Enum::name)
                .collect(Collectors.toUnmodifiableSet());
        return new CurrentActor(id, names);
    }

    private static void logCreated(String entity, String reference, UUID id) {
        LOGGER.info("demo_seed entity={} reference={} id={} outcome=created",
                entity, reference, id);
    }

    private static void logSkipped(String entity, String reference, UUID id) {
        LOGGER.info("demo_seed entity={} reference={} id={} outcome=skipped",
                entity, reference, id);
    }

    private record DemoUsers(UUID pmOne, UUID pmTwo, UUID buyer, UUID viewer) {
    }

    private record DemoCatalogue(UUID supplierOne, UUID supplierTwo, UUID supplierThree,
                                 UUID productOne, UUID productTwo, UUID productThree,
                                 UUID productFour) {
    }

    private record DemoRfq(UUID id, String number, List<RfqLineResponse> lines, RfqStatus status) {
    }

    private record DemoOffers(UUID firstOfferId, UUID secondOfferId) {
    }

    private record DemoOrder(UUID id, String number, List<OrderLineResponse> lines) {
    }

    private record DemoDelivery(UUID orderId, UUID deliveryId) {
    }
}

