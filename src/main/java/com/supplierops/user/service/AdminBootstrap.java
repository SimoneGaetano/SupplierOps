package com.supplierops.user.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.supplierops.common.error.WeakPasswordException;
import com.supplierops.user.domain.AppUser;
import com.supplierops.user.repository.AppUserRepository;

/**
 * Bootstrap sicuro del primo amministratore da variabili d'ambiente.
 *
 * <p>All'avvio:</p>
 * <ul>
 *   <li>se esiste già almeno un utente non fa nulla, quindi riavvii successivi non duplicano;</li>
 *   <li>se il database è vuoto e le variabili sono presenti, crea un ADMIN con password BCrypt;</li>
 *   <li>se il database è vuoto e le variabili mancano, registra un avviso e non crea nulla:
 *       l'applicazione parte comunque, così un ambiente senza bootstrap resta utilizzabile per
 *       diagnosi e test.</li>
 * </ul>
 *
 * <p>Nessuna credenziale viene scritta nei log. Una password di bootstrap che non rispetta la
 * policy interrompe l'avvio: è una configurazione errata, non un caso da ignorare in silenzio.</p>
 */
@Component
@Order(0)
@EnableConfigurationProperties(BootstrapAdminProperties.class)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository userRepository;
    private final UserService userService;
    private final BootstrapAdminProperties properties;

    public AdminBootstrap(AppUserRepository userRepository, UserService userService,
                          BootstrapAdminProperties properties) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            LOGGER.debug("Bootstrap admin: esistono già utenti, nessuna azione");
            return;
        }
        String email = properties.email();
        String password = properties.password();
        if (isBlank(email) || isBlank(password)) {
            LOGGER.warn("security_event=bootstrap_skipped reason=missing_credentials"
                    + " hint=impostare SUPPLIEROPS_BOOTSTRAP_ADMIN_EMAIL e SUPPLIEROPS_BOOTSTRAP_ADMIN_PASSWORD");
            return;
        }
        try {
            AppUser admin = userService.createBootstrapAdmin(email, password);
            LOGGER.info("security_event=bootstrap_admin_created user_id={}", admin.getId());
        } catch (WeakPasswordException exception) {
            throw new IllegalStateException(
                    "SUPPLIEROPS_BOOTSTRAP_ADMIN_PASSWORD non valida: " + exception.getMessage(), exception);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
