package com.supplierops.report.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

/** Arrotondamento dei KPI e regola del denominatore zero. */
class KpiRatiosTest {

    @Test
    void aZeroDenominatorProducesNoValueInsteadOfZero() {
        // "Nessun ordine completato" e "tutti in ritardo" non sono la stessa cosa.
        assertThat(KpiRatios.of(0, 0)).isNull();
        assertThat(KpiRatios.of(7, 0)).isNull();
        assertThat(KpiRatios.of(BigDecimal.ZERO, BigDecimal.ZERO)).isNull();
        assertThat(KpiRatios.of(new BigDecimal("4"), new BigDecimal("0.0000"))).isNull();
        assertThat(KpiRatios.of(BigDecimal.ZERO, null)).isNull();
    }

    @Test
    void ratiosAreRoundedHalfUpToFourDecimals() {
        assertThat(KpiRatios.of(1, 3)).isEqualByComparingTo("0.3333");
        assertThat(KpiRatios.of(2, 3)).isEqualByComparingTo("0.6667");
        assertThat(KpiRatios.of(1, 1)).isEqualByComparingTo("1.0000");
        assertThat(KpiRatios.of(0, 4)).isEqualByComparingTo("0.0000");
        assertThat(KpiRatios.of(5, 1)).isEqualByComparingTo("5.0000");
    }

    @Test
    void quantitiesAreDividedWithTheSameRule() {
        assertThat(KpiRatios.of(new BigDecimal("4"), new BigDecimal("10")))
                .isEqualByComparingTo("0.4000");
        assertThat(KpiRatios.of(new BigDecimal("10.0000"), new BigDecimal("10.0000")))
                .isEqualByComparingTo("1.0000");
    }
}
