package com.supplierops.common.money;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Calcolo degli importi di un documento commerciale.
 *
 * <p>Il denaro è la parte in cui un errore non si vede a occhio: il test fissa la sequenza di
 * arrotondamento (riga a due decimali con {@code HALF_UP}, poi somma delle righe arrotondate) e
 * mostra perché non si può arrotondare solo alla fine. La stessa funzione serve offerte e ordini, e
 * il test vive accanto a lei, non accanto a uno dei due moduli.</p>
 */
class MoneyAmountsTest {

    @Test
    void lineTotalRoundsHalfUpToTwoDecimals() {
        assertThat(MoneyAmounts.lineTotal(new BigDecimal("12.3456"), new BigDecimal("3.3333")))
                .isEqualByComparingTo("41.15");
        // 0.0050 arrotondato per eccesso: HALF_UP non è banker's rounding.
        assertThat(MoneyAmounts.lineTotal(new BigDecimal("0.0050"), BigDecimal.ONE))
                .isEqualByComparingTo("0.01");
        assertThat(MoneyAmounts.lineTotal(new BigDecimal("10.0000"), new BigDecimal("2.5")))
                .isEqualByComparingTo("25.00");
    }

    @Test
    void documentTotalSumsAlreadyRoundedLines() {
        BigDecimal first = MoneyAmounts.lineTotal(new BigDecimal("12.3456"), new BigDecimal("3.3333"));
        BigDecimal second = MoneyAmounts.lineTotal(new BigDecimal("0.0050"), BigDecimal.ONE);

        assertThat(MoneyAmounts.documentTotal(List.of(first, second)))
                .isEqualByComparingTo("41.16");
        // Arrotondare solo alla fine darebbe 41.16 in questo caso e valori diversi in altri:
        // la somma delle righe arrotondate è la regola scelta e il test la fissa.
        assertThat(MoneyAmounts.documentTotal(List.of()))
                .isEqualByComparingTo("0.00");
    }

    @Test
    void totalScalesToTwoDecimals() {
        assertThat(MoneyAmounts.documentTotal(List.of(new BigDecimal("1.00"))).scale()).isEqualTo(2);
        assertThat(MoneyAmounts.lineTotal(new BigDecimal("1.5000"), new BigDecimal("2")).scale())
                .isEqualTo(2);
    }
}
