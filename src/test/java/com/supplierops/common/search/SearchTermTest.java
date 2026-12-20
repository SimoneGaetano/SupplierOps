package com.supplierops.common.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * Unit test del termine di ricerca condiviso.
 *
 * <p>Il caso che conta è l'escaping: un utente che cerca {@code 50%} o {@code a_b} deve trovare
 * quel testo, non usare i caratteri jolly di SQL. Il carattere di escape è {@code !}, lo stesso
 * dichiarato nelle query con {@code escape '!'}.</p>
 */
class SearchTermTest {

    @Test
    void blankSearchMeansNoFilter() {
        assertThat(SearchTerm.like(null)).isNull();
        assertThat(SearchTerm.like("")).isNull();
        assertThat(SearchTerm.like("   ")).isNull();
    }

    @Test
    void termIsTrimmedLowercasedAndWrapped() {
        assertThat(SearchTerm.like("  Acme  ")).isEqualTo("%acme%");
        assertThat(SearchTerm.like("RFQ-2026")).isEqualTo("%rfq-2026%");
    }

    @Test
    void percentAndUnderscoreBecomeLiteral() {
        assertThat(SearchTerm.like("50%")).isEqualTo("%50!%%");
        assertThat(SearchTerm.like("a_b")).isEqualTo("%a!_b%");
    }

    @Test
    void escapeCharacterIsEscapedItself() {
        assertThat(SearchTerm.like("!")).isEqualTo("%!!%");
        assertThat(SearchTerm.like("a!b%c_d")).isEqualTo("%a!!b!%c!_d%");
    }

    @Test
    void prefixKeepsTheEscapingAndOnlyTheTrailingWildcard() {
        assertThat(SearchTerm.prefix(null)).isNull();
        assertThat(SearchTerm.prefix("")).isNull();
        assertThat(SearchTerm.prefix("   ")).isNull();
        assertThat(SearchTerm.prefix("  Ronchi ")).isEqualTo("ronchi%");
        assertThat(SearchTerm.prefix("RFQ-2026")).isEqualTo("rfq-2026%");
        assertThat(SearchTerm.prefix("50%")).isEqualTo("50!%%");
        assertThat(SearchTerm.prefix("a_b!")).isEqualTo("a!_b!!%");
    }
}
