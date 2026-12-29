import { describe, expect, it } from 'vitest';

import {
  EMPTY_VALUE,
  formatBusinessDate,
  formatDays,
  formatInstant,
  formatInteger,
  formatMoney,
  formatNumber,
  formatQuantity,
  formatRatio,
  formatText,
} from './format';

/** Normalizza gli spazi unificatori che Intl mette attorno al simbolo di valuta. */
function plain(value: string): string {
  return value.replace(/[\u00a0\u202f]/g, ' ');
}

describe('formattazione', () => {
  it('mostra un valore assente come «—», mai come zero', () => {
    expect(formatRatio(null)).toBe(EMPTY_VALUE);
    expect(formatRatio(undefined)).toBe(EMPTY_VALUE);
    expect(formatDays(null)).toBe(EMPTY_VALUE);
    expect(formatNumber(null)).toBe(EMPTY_VALUE);
    expect(formatInteger(null)).toBe(EMPTY_VALUE);
    expect(formatInteger(undefined)).toBe(EMPTY_VALUE);
    expect(formatMoney(null)).toBe(EMPTY_VALUE);
    expect(formatMoney(undefined)).toBe(EMPTY_VALUE);
    expect(formatQuantity(null)).toBe(EMPTY_VALUE);
    expect(formatText(null)).toBe(EMPTY_VALUE);
    expect(formatText('   ')).toBe(EMPTY_VALUE);
    expect(formatBusinessDate(null)).toBe(EMPTY_VALUE);
    expect(formatBusinessDate('')).toBe(EMPTY_VALUE);
    expect(formatInstant(null)).toBe(EMPTY_VALUE);
  });

  it('distingue lo zero dal valore assente', () => {
    expect(formatRatio(0)).toBe('0,0%');
    expect(formatDays(0)).toBe('0,0 gg');
    expect(formatNumber(0)).toBe('0,0');
    expect(formatInteger(0)).toBe('0');
    expect(plain(formatMoney(0, 'EUR'))).toBe('0,00 €');
  });

  it('i conteggi interi non hanno decimali (1, non 1,0)', () => {
    expect(formatInteger(1)).toBe('1');
    expect(formatInteger(4)).toBe('4');
    expect(formatInteger(1.0)).toBe('1');
  });

  it('formatta rapporti e giorni con i numeri italiani', () => {
    expect(formatRatio(0.5)).toBe('50,0%');
    expect(formatRatio(0.9567)).toBe('95,7%');
    expect(formatDays(2.25)).toBe('2,3 gg');
  });

  it('formatta importi e quantità: virgola solo in visualizzazione, numeri invariati', () => {
    // La spaziatura delle migliaia dipende dai dati ICU di Node: qui conta la virgola decimale.
    expect(plain(formatMoney(1234.5, 'EUR'))).toMatch(/^1\.?234,50 €$/);
    expect(plain(formatMoney(0.1 + 0.2, 'EUR'))).toBe('0,30 €');
    expect(formatQuantity(12.5)).toBe('12,5');
    expect(formatQuantity(3)).toBe('3');
    expect(formatQuantity(0.125)).toBe('0,125');
  });

  it('mostra le date di business come sono, senza conversione di fuso', () => {
    expect(formatBusinessDate('2026-12-31')).toBe('31/12/2026');
    expect(formatBusinessDate('2026-01-01')).toBe('01/01/2026');
  });

  it('mostra gli istanti come data e ora locali', () => {
    const formatted = formatInstant('2026-12-21T10:15:00Z');
    expect(formatted).not.toBe(EMPTY_VALUE);
    expect(formatted).toMatch(/\d{2}\/\d{2}\/\d{4}/);
  });

  it("restituisce il testo quando c'è", () => {
    expect(formatText('Milano')).toBe('Milano');
  });
});
