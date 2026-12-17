package com.supplierops.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.supplierops.common.security.CurrentActor;
import com.supplierops.offer.repository.OfferRepository;
import com.supplierops.rfq.domain.Rfq;
import com.supplierops.rfq.repository.RfqRepository;
import com.supplierops.rfq.service.RfqService;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;
import com.supplierops.user.repository.AppUserRepository;

/**
 * Guardia della richiesta demo dedicata all'intake: se esiste ma è annullata o scaduta, il seeder
 * si ferma con un messaggio che la nomina e chiede di azzerare il database demo.
 *
 * <p>Da {@code SENT} in poi la scadenza non si modifica (D23): non esiste un percorso applicativo
 * per rinnovarla. La scadenza si simula portando la data nel passato con un aggiornamento diretto
 * sul database, che è lo stato in cui la richiesta si troverebbe dopo il 31/12/2030; l'annullamento
 * passa invece da {@code RfqService.cancel}. Dopo ogni caso la richiesta viene riportata allo
 * stato iniziale, così il test non lascia il contesto in uno stato che il seeder rifiuta.</p>
 */
@SpringBootTest(properties = "supplierops.demo.seed=true")
@Testcontainers
class DemoDataSeederIntakeGuardIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"));

    @Autowired
    private DemoDataSeeder seeder;

    @Autowired
    private RfqRepository rfqRepository;

    @Autowired
    private RfqService rfqService;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private OfferRepository offerRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    @Test
    void anExpiredOrCancelledIntakeRfqStopsTheSeederWithoutBeingModified() {
        Rfq intake = rfqRepository
                .findFirstByTitleIgnoreCase(DemoDataSeeder.DEMO_INTAKE_RFQ_TITLE).orElseThrow();
        String intakeId = intake.getId().toString();
        int offersBefore = (int) offerRepository.count();

        // Scaduta: lo stato che la richiesta avrebbe dopo il 31/12/2030, con la stessa scadenza
        // immutabile portata nel passato.
        LocalDate yesterday = LocalDate.now(clock).minusDays(1);
        jdbcTemplate.update("update rfq set due_date = ? where id = cast(? as uuid)",
                yesterday, intakeId);
        assertThatThrownBy(() -> seeder.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(intake.getNumber())
                .hasMessageContaining("scaduta")
                .hasMessageContaining("azzerare il database demo");
        assertThat(rfqRepository.findById(intake.getId()).orElseThrow().getDueDate())
                .as("la scadenza non viene rinnovata in silenzio").isEqualTo(yesterday);

        // Riportata alla scadenza del seed, la seconda esecuzione non fallisce e non tocca nulla.
        jdbcTemplate.update("update rfq set due_date = ? where id = cast(? as uuid)",
                DemoDataSeeder.DEMO_INTAKE_RFQ_DUE_DATE, intakeId);
        seeder.run(null);

        // Annullata: passa dal caso d'uso reale, quindi rispetta la macchina a stati.
        AppUser buyer = userRepository
                .findByEmailIgnoreCase("buyer@demo.supplierops.example").orElseThrow();
        CurrentActor actor = new CurrentActor(buyer.getId(), Set.of(UserRole.BUYER.name()));
        rfqService.cancel(intake.getId(), actor);
        assertThatThrownBy(() -> seeder.run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(intake.getNumber())
                .hasMessageContaining("annullata")
                .hasMessageContaining("azzerare il database demo");
        assertThat(rfqRepository.findById(intake.getId()).orElseThrow().getStatus().name())
                .as("lo stato annullato non viene cambiato dal seeder").isEqualTo("CANCELLED");

        // Riportata in SENT, il seeder torna a saltarla senza modificarla.
        jdbcTemplate.update("update rfq set status = 'SENT', cancelled_at = null"
                + " where id = cast(? as uuid)", intakeId);
        seeder.run(null);
        Rfq restored = rfqRepository.findById(intake.getId()).orElseThrow();
        assertThat(restored.getStatus().name()).isEqualTo("SENT");
        assertThat(restored.getDueDate()).isEqualTo(DemoDataSeeder.DEMO_INTAKE_RFQ_DUE_DATE);
        assertThat(offerRepository.count()).isEqualTo(offersBefore);
    }
}
