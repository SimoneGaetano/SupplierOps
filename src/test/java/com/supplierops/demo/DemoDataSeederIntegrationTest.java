package com.supplierops.demo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.supplierops.catalog.repository.ProductRepository;
import com.supplierops.delivery.repository.DeliveryRepository;
import com.supplierops.incident.domain.IncidentStatus;
import com.supplierops.incident.repository.IncidentRepository;
import com.supplierops.offer.domain.OfferStatus;
import com.supplierops.offer.repository.OfferRepository;
import com.supplierops.order.domain.FulfillmentStatus;
import com.supplierops.order.domain.OrderStatus;
import com.supplierops.order.domain.PurchaseOrder;
import com.supplierops.order.repository.PurchaseOrderRepository;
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

    @Test
    void createsTheDemoDatasetAndDoesNotDuplicateItOnASecondRun() {
        assertDemoDataset();
        seeder.run(null);
        seeder.run(null);
        assertDemoDataset();
    }

    private void assertDemoDataset() {
        assertThat(userRepository.count()).isEqualTo(4);
        assertThat(supplierRepository.count()).isEqualTo(3);
        assertThat(productRepository.count()).isEqualTo(4);
        assertThat(rfqRepository.count()).isEqualTo(1);
        assertThat(offerRepository.count()).isEqualTo(2);
        assertThat(orderRepository.count()).isEqualTo(1);
        assertThat(deliveryRepository.count()).isEqualTo(1);
        assertThat(incidentRepository.count()).isEqualTo(1);

        assertThat(rfqRepository.findAll().get(0).getStatus()).isEqualTo(RfqStatus.AWARDED);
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
    }
}
