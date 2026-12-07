package com.supplierops;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.supplierops.user.domain.AppUser;
import com.supplierops.user.domain.UserRole;
import com.supplierops.user.repository.AppUserRepository;
import com.supplierops.user.service.AdminBootstrap;

/**
 * Bootstrap del primo amministratore: caso "variabili presenti e database vuoto".
 *
 * <p>Classe separata con container dedicato: il bootstrap gira alla creazione del contesto, quindi
 * deve partire da un database realmente vuoto e non condiviso con gli altri test.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "supplierops.bootstrap.admin.email=Admin@Example.com",
        "supplierops.bootstrap.admin.password=password-di-bootstrap-lunga"
})
@Testcontainers
class AdminBootstrapCreatedIntegrationTest {

    private static final String RAW_PASSWORD = "password-di-bootstrap-lunga";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"));

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AdminBootstrap adminBootstrap;

    @Test
    void createsExactlyOneAdminWithBcryptPassword() {
        assertThat(userRepository.count()).isEqualTo(1);

        AppUser admin = userRepository.findByEmailIgnoreCase("admin@example.com").orElseThrow();
        assertThat(admin.getEmail()).isEqualTo("admin@example.com");
        assertThat(admin.getRoles()).containsExactly(UserRole.ADMIN);
        assertThat(admin.isActive()).isTrue();
        assertThat(admin.getCreatedBy()).isNull();
        assertThat(admin.getPasswordHash()).isNotEqualTo(RAW_PASSWORD);
        assertThat(admin.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches(RAW_PASSWORD, admin.getPasswordHash())).isTrue();
    }

    @Test
    void secondStartupDoesNotCreateDuplicates() {
        adminBootstrap.run(new DefaultApplicationArguments());

        assertThat(userRepository.count()).isEqualTo(1);
    }
}
