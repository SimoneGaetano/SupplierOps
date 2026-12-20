package com.supplierops.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.supplierops.catalog.repository.ProductRepository;
import com.supplierops.common.number.BusinessNumber;
import com.supplierops.delivery.repository.DeliveryRepository;
import com.supplierops.incident.domain.IncidentStatus;
import com.supplierops.incident.repository.IncidentRepository;
import com.supplierops.offer.domain.OfferStatus;
import com.supplierops.offer.repository.OfferRepository;
import com.supplierops.order.domain.FulfillmentStatus;
import com.supplierops.order.domain.OrderStatus;
import com.supplierops.order.domain.PurchaseOrder;
import com.supplierops.order.repository.PurchaseOrderRepository;
import com.supplierops.rfq.domain.Rfq;
import com.supplierops.rfq.domain.RfqStatus;
import com.supplierops.rfq.repository.RfqRepository;
import com.supplierops.supplier.repository.SupplierRepository;
import com.supplierops.user.repository.AppUserRepository;

/**
 * Verifica che il seeder dimostrativo produca l'insieme atteso e che una seconda esecuzione non
 * duplichi nulla.
 *
 * <p>Il contesto si avvia con {@code supplierops.demo.seed=true}: il seeder gira già come
 * {@code ApplicationRunner} e il test può chiamarlo altre due volte. Il database è il PostgreSQL 18
 * reale di Testcontainers, quindi il test attraversa le stesse migrazioni e gli stessi vincoli
 * dell'ambiente di produzione. Nessun test dipende dall'URL pubblico della demo.</p>
 */
@SpringBootTest(properties = "supplierops.demo.seed=true")
@Testcontainers
class DemoDataSeederIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"));

    @Autowired
    private DemoDataSeeder seeder;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private RfqRepository rfqRepository;

    @Autowired
    private OfferRepository offerRepository;

    @Autowired
    private PurchaseOrderRepository orderRepository;

    @Autowired
    private DeliveryRepository deliveryRepository;

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    @Test
    void createsTheDemoDatasetAndDoesNotDuplicateItOnASecondRun() {
        assertDemoDataset();
        Rfq intakeBefore = intakeRfq();
        Instant sentAtBefore = intakeBefore.getSentAt();
        LocalDate dueDateBefore = intakeBefore.getDueDate();

        seeder.run(null);
        seeder.run(null);

        assertDemoDataset();
        Rfq intakeAfter = intakeRfq();
        // D23: la richiesta dedicata all'intake non si tocca dopo l'invio.
        assertThat(intakeAfter.getId()).isEqualTo(intakeBefore.getId());
        assertThat(intakeAfter.getNumber()).isEqualTo(intakeBefore.getNumber());
        assertThat(intakeAfter.getStatus()).isEqualTo(RfqStatus.SENT);
        assertThat(intakeAfter.getDueDate()).isEqualTo(dueDateBefore);
        assertThat(intakeAfter.getSentAt()).isEqualTo(sentAtBefore);
    }

    private void assertDemoDataset() {
        assertThat(userRepository.count()).isEqualTo(4);
        assertThat(supplierRepository.count()).isEqualTo(3);
        assertThat(productRepository.count()).isEqualTo(4);
        assertThat(rfqRepository.count()).isEqualTo(2);
        assertThat(offerRepository.count()).isEqualTo(2);
        assertThat(orderRepository.count()).isEqualTo(1);
        assertThat(deliveryRepository.count()).isEqualTo(1);
        assertThat(incidentRepository.count()).isEqualTo(1);

        assertThat(rfqRepository.findAll())
                .filteredOn(rfq -> rfq.getStatus() == RfqStatus.AWARDED)
                .hasSize(1);
        assertThat(offerRepository.findAll())
                .filteredOn(offer -> offer.getStatus() == OfferStatus.SELECTED)
                .hasSize(1);
        assertThat(offerRepository.findAll())
                .filteredOn(offer -> offer.getStatus() == OfferStatus.REJECTED)
                .hasSize(1);

        PurchaseOrder order = orderRepository.findAll().get(0);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.APPROVED);
        // La consegna parziale deve lasciare l'ordine in uno stato incompleto, non RECEIVED.
        assertThat(order.getFulfillmentStatus()).isEqualTo(FulfillmentStatus.PARTIALLY_RECEIVED);
        // L'incidente resta aperto: documenta il problema, non lo chiude.
        assertThat(incidentRepository.findAll().get(0).getStatus()).isEqualTo(IncidentStatus.OPEN);

        // La seconda richiesta demo è dedicata ai cinque campioni dell'intake.
        Rfq intake = intakeRfq();
        String expectedNumber = BusinessNumber.format("RFQ", LocalDate.now(clock).getYear(), 2);
        assertThat(intake.getNumber()).isEqualTo(expectedNumber);
        assertThat(intake.getNumber()).endsWith("-000002");
        assertThat(intake.getStatus()).isEqualTo(RfqStatus.SENT);
        assertThat(intake.getDueDate()).isEqualTo(DemoDataSeeder.DEMO_INTAKE_RFQ_DUE_DATE);
        assertThat(intake.getDueDate()).isEqualTo(LocalDate.of(2030, 12, 31));
        assertThat(intake.getTitle()).isEqualTo(DemoDataSeeder.DEMO_INTAKE_RFQ_TITLE);

        String intakeId = intake.getId().toString();
        List<String> skus = jdbcTemplate.queryForList("""
                select p.sku
                  from rfq_line l
                  join product p on p.id = l.product_id
                 where l.rfq_id = cast(? as uuid)
                 order by p.sku
                """, String.class, intakeId);
        assertThat(skus).containsExactly("DEMO-001", "DEMO-002", "DEMO-003", "DEMO-004");
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from rfq_invited_supplier where rfq_id = cast(? as uuid)",
                Integer.class, intakeId)).isEqualTo(3);
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from offer where rfq_id = cast(? as uuid)",
                Integer.class, intakeId)).as("nessuna offerta sulla richiesta dedicata").isZero();
    }

    private Rfq intakeRfq() {
        return rfqRepository.findFirstByTitleIgnoreCase(DemoDataSeeder.DEMO_INTAKE_RFQ_TITLE)
                .orElseThrow(() -> new AssertionError(
                        "Richiesta dedicata all'intake non creata dal seeder"));
    }
}
