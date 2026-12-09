package com.supplierops.rfq.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * Unit test del formato del numero leggibile della richiesta di offerta.
 *
 * <p>Il numero è ciò che buyer e fornitori si dicono al telefono: il formato non è un dettaglio
 * estetico, perché il database lo impone con un {@code check} e il client lo cerca con {@code q}.</p>
 */
class RfqNumberTest {

    @Test
    void numberIsPrefixedByYearAndPaddedToSixDigits() {
        assertThat(RfqNumber.format(2026, 42)).isEqualTo("RFQ-2026-000042");
        assertThat(RfqNumber.format(2027, 1)).isEqualTo("RFQ-2027-000001");
        assertThat(RfqNumber.format(2026, RfqNumber.MAX_SEQUENCE_VALUE)).isEqualTo("RFQ-2026-999999");
    }

    @Test
    void sequenceMustStayWithinSixDigits() {
        assertThatThrownBy(() -> RfqNumber.format(2026, 0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fuori intervallo");
        assertThatThrownBy(() -> RfqNumber.format(2026, RfqNumber.MAX_SEQUENCE_VALUE + 1))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void yearMustHaveFourDigits() {
        assertThatThrownBy(() -> RfqNumber.format(26, 7))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
