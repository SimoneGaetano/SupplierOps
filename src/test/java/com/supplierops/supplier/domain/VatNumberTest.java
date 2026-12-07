package com.supplierops.supplier.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.supplierops.common.error.InvalidRequestException;

/**
 * Normalizzazione e validazione della partita IVA, senza database.
 *
 * <p>È la regola che rende possibile l'unicità: se il valore salvato non fosse normalizzato, lo
 * stesso fornitore potrebbe entrare due volte con due grafie diverse.</p>
 */
class VatNumberTest {

    @Test
    void normalizeRemovesSpacesAndUppercases() {
        assertThat(VatNumber.normalize("it 123 456 78901")).isEqualTo("IT12345678901");
        assertThat(VatNumber.normalize("  IT12345678901  ")).isEqualTo("IT12345678901");
        assertThat(VatNumber.normalize("de\t123456789")).isEqualTo("DE123456789");
    }

    @Test
    void normalizeOfNullStaysNull() {
        assertThat(VatNumber.normalize(null)).isNull();
    }

    @Test
    void requireValidAcceptsNormalizedValuesWithinTheLimits() {
        VatNumber.requireValid("IT12");
        VatNumber.requireValid("IT12345678901");
        VatNumber.requireValid("A".repeat(VatNumber.MAX_LENGTH));
    }

    @Test
    void requireValidRejectsValuesThatCannotBeStored() {
        assertThatThrownBy(() -> VatNumber.requireValid(null))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> VatNumber.requireValid("IT1"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> VatNumber.requireValid("A".repeat(VatNumber.MAX_LENGTH + 1)))
                .isInstanceOf(InvalidRequestException.class);
        // minuscolo o trattino: non sono valori normalizzati, quindi non si salvano
        assertThatThrownBy(() -> VatNumber.requireValid("it12345678901"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> VatNumber.requireValid("IT-12345678901"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void inputPatternAllowsSpacesButRequiresALetterOrDigit() {
        assertThat("IT 123 456 78901").matches(VatNumber.INPUT_PATTERN);
        assertThat("    ").doesNotMatch(VatNumber.INPUT_PATTERN);
        assertThat("IT-123").doesNotMatch(VatNumber.INPUT_PATTERN);
    }
}
