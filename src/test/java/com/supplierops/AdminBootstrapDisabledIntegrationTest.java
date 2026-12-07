package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.supplierops.user.repository.AppUserRepository;
import com.supplierops.user.service.AdminBootstrap;

/**
 * Bootstrap senza variabili: l'applicazione parte, registra un avviso e non crea utenti.
 *
 * <p>Il container è dedicato perché il verificarsi di un utente creato da un altro test
 * renderebbe il caso non significativo.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "supplierops.bootstrap.admin.email=",
        "supplierops.bootstrap.admin.password="
})
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
class AdminBootstrapDisabledIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"));

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private AdminBootstrap adminBootstrap;

    @Test
    void doesNotCreateUsersAndLogsWarning(CapturedOutput output) {
        assertThat(userRepository.count()).isZero();

        adminBootstrap.run(new DefaultApplicationArguments());

        assertThat(userRepository.count()).isZero();
        assertThat(output).contains("security_event=bootstrap_skipped");
    }
}
