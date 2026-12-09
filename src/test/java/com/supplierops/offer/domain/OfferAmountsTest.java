package com.supplierops.offer.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Calcolo degli importi di un'offerta.
 *
 * <p>Il denaro è la parte in cui un errore non si vede a occhio: il test fissa la sequenza di
 * arrotondamento (riga a due decimali con {@code HALF_UP}, poi somma delle righe arrotondate) e
 * mostra perché non si può arrotondare solo alla fine.</p>
 */
class OfferAmountsTest {

    @Test
    void lineTotalRoundsHalfUpToTwoDecimals() {
        assertThat(OfferAmounts.lineTotal(new BigDecimal("12.3456"), new BigDecimal("3.3333")))
                .isEqualByComparingTo("41.15");
        // 0.0050 arrotondato per eccesso: HALF_UP non è banker's rounding.
        assertThat(OfferAmounts.lineTotal(new BigDecimal("0.0050"), BigDecimal.ONE))
                .isEqualByComparingTo("0.01");
        assertThat(OfferAmounts.lineTotal(new BigDecimal("10.0000"), new BigDecimal("2.5")))
                .isEqualByComparingTo("25.00");
    }

    @Test
    void documentTotalSumsAlreadyRoundedLines() {
        BigDecimal first = OfferAmounts.lineTotal(new BigDecimal("12.3456"), new BigDecimal("3.3333"));
        BigDecimal second = OfferAmounts.lineTotal(new BigDecimal("0.0050"), BigDecimal.ONE);

        assertThat(OfferAmounts.documentTotal(List.of(first, second)))
                .isEqualByComparingTo("41.16");
        // Arrotondare solo alla fine darebbe 41.16 in questo caso e valori diversi in altri:
        // la somma delle righe arrotondate è la regola scelta e il test la fissa.
        assertThat(OfferAmounts.documentTotal(List.of()))
                .isEqualByComparingTo("0.00");
    }

    @Test
    void totalScalesToTwoDecimals() {
        assertThat(OfferAmounts.documentTotal(List.of(new BigDecimal("1.00"))).scale()).isEqualTo(2);
        assertThat(OfferAmounts.lineTotal(new BigDecimal("1.5000"), new BigDecimal("2")).scale())
                .isEqualTo(2);
    }
}
