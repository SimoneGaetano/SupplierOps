package com.supplierops.user.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.supplierops.common.error.WeakPasswordException;

/**
 * Policy della password: solo lunghezza, nessuna regola di composizione.
 *
 * <p>Il confine è 12 caratteri: 11 sono rifiutati, 12 accettati, oltre 128 rifiutati. Il test fissa
 * il comportamento su cui contano sia l'API sia il bootstrap.</p>
 */
class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsExactlyTwelveCharacters() {
        assertThatCode(() -> policy.validate("123456789012")).doesNotThrowAnyException();
    }

    @Test
    void acceptsLongPasswordUpToTheLimit() {
        assertThatCode(() -> policy.validate("a".repeat(128))).doesNotThrowAnyException();
    }

    @Test
    void rejectsTooShortPassword() {
        assertThatThrownBy(() -> policy.validate("12345678901"))
                .isInstanceOf(WeakPasswordException.class)
                .hasMessageContaining("12");
    }

    @Test
    void rejectsTooLongPassword() {
        assertThatThrownBy(() -> policy.validate("a".repeat(129)))
                .isInstanceOf(WeakPasswordException.class)
                .hasMessageContaining("128");
    }

    @Test
    void rejectsNullPassword() {
        assertThatThrownBy(() -> policy.validate(null))
                .isInstanceOf(WeakPasswordException.class);
    }
}
