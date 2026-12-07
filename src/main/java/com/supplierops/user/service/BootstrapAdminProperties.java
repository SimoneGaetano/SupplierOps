package com.supplierops.user.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Credenziali del primo amministratore, lette solo da variabili d'ambiente.
 *
 * <p>Le property arrivano da {@code SUPPLIEROPS_BOOTSTRAP_ADMIN_EMAIL} e
 * {@code SUPPLIEROPS_BOOTSTRAP_ADMIN_PASSWORD}: nel repository non esiste alcun valore, nemmeno
 * di default. Se mancano e il database è vuoto l'applicazione parte ma non crea utenti.</p>
 *
 * @param email email dell'amministratore da creare al primo avvio
 * @param password password in chiaro, hashata con BCrypt prima del salvataggio
 */
@ConfigurationProperties(prefix = "supplierops.bootstrap.admin")
public record BootstrapAdminProperties(String email, String password) {
}
