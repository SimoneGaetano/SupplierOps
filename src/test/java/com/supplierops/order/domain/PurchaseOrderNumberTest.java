package com.supplierops.order.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * Formato del numero leggibile dell'ordine.
 *
 * <p>Il numero è ciò che si dice al fornitore al telefono: il formato è un contratto, non una
 * preferenza. Il test copre anche i due limiti — anno a quattro cifre e progressivo a sei — perché
 * superarli produrrebbe un valore che il vincolo del database rifiuterebbe.</p>
 */
class PurchaseOrderNumberTest {

    @Test
    void formatsTheNumberWithSixPaddedDigits() {
        assertThat(PurchaseOrderNumber.format(2026, 1)).isEqualTo("PO-2026-000001");
        assertThat(PurchaseOrderNumber.format(2026, 42)).isEqualTo("PO-2026-000042");
        assertThat(PurchaseOrderNumber.format(2031, 999_999)).isEqualTo("PO-2031-999999");
    }

    @Test
    void rejectsAYearThatIsNotFourDigits() {
        assertThatThrownBy(() -> PurchaseOrderNumber.format(26, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Anno non valido");
    }

    @Test
    void rejectsAProgressivoOutsideTheSixDigitRange() {
        assertThatThrownBy(() -> PurchaseOrderNumber.format(2026, 0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fuori intervallo");
        assertThatThrownBy(() -> PurchaseOrderNumber.format(2026, 1_000_000))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("fuori intervallo");
    }
}
