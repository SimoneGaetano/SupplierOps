package com.supplierops.common.number;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * Formato del numero leggibile condiviso da richieste di offerta e ordini.
 *
 * <p>Il numero è ciò che si dice al fornitore al telefono: il formato è un contratto, non una
 * preferenza. I casi coprono entrambi i prefissi in uso — {@code RFQ} e {@code PO} — e i due limiti,
 * anno a quattro cifre e progressivo a sei: superarli produrrebbe un valore che i vincoli del
 * database rifiuterebbero. Le asserzioni sono le stesse che prima vivevano nelle due classi gemelle
 * del formato.</p>
 */
class BusinessNumberTest {

    @Test
    void requestForQuotationNumbersKeepPrefixYearAndSixDigits() {
        assertThat(BusinessNumber.format("RFQ", 2026, 42)).isEqualTo("RFQ-2026-000042");
        assertThat(BusinessNumber.format("RFQ", 2027, 1)).isEqualTo("RFQ-2027-000001");
        assertThat(BusinessNumber.format("RFQ", 2026, BusinessNumber.MAX_SEQUENCE_VALUE))
                .isEqualTo("RFQ-2026-999999");
    }

    @Test
    void purchaseOrderNumbersKeepPrefixYearAndSixDigits() {
        assertThat(BusinessNumber.format("PO", 2026, 1)).isEqualTo("PO-2026-000001");
        assertThat(BusinessNumber.format("PO", 2026, 42)).isEqualTo("PO-2026-000042");
        assertThat(BusinessNumber.format("PO", 2031, 999_999)).isEqualTo("PO-2031-999999");
    }

    @Test
    void sequenceMustStayWithinSixDigits() {
        assertThatThrownBy(() -> BusinessNumber.format("RFQ", 2026, 0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fuori intervallo");
        assertThatThrownBy(() -> BusinessNumber.format("PO", 2026, 0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fuori intervallo");
        assertThatThrownBy(() -> BusinessNumber.format("PO", 2026, 1_000_000))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fuori intervallo");
        assertThatThrownBy(() -> BusinessNumber.format("RFQ", 2026, BusinessNumber.MAX_SEQUENCE_VALUE + 1))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void yearMustHaveFourDigits() {
        assertThatThrownBy(() -> BusinessNumber.format("RFQ", 26, 7))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Anno non valido");
        assertThatThrownBy(() -> BusinessNumber.format("PO", 26, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Anno non valido");
    }

    @Test
    void prefixIsRequired() {
        assertThatThrownBy(() -> BusinessNumber.format("  ", 2026, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Prefisso");
        assertThatThrownBy(() -> BusinessNumber.format(null, 2026, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Prefisso");
    }
}
