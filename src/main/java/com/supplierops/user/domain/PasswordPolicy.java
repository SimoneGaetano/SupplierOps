package com.supplierops.user.domain;

import org.springframework.stereotype.Component;

import com.supplierops.common.error.WeakPasswordException;

/**
 * Policy della password, applicata a creazione utente, cambio password e bootstrap.
 *
 * <p>Regola volutamente semplice: <strong>almeno 12 caratteri</strong>, nessun requisito di
 * composizione (maiuscole, simboli, ...). Una soglia di lunghezza è più efficace e più facile da
 * spiegare di regole di complessità, che spingono verso varianti prevedibili. Il limite massimo
 * protegge da input abnormi prima dell'hash BCrypt.</p>
 */
@Component
public class PasswordPolicy {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;

    public void validate(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < MIN_LENGTH) {
            throw new WeakPasswordException("La password deve contenere almeno " + MIN_LENGTH + " caratteri");
        }
        if (rawPassword.length() > MAX_LENGTH) {
            throw new WeakPasswordException("La password non può superare " + MAX_LENGTH + " caratteri");
        }
    }
}
