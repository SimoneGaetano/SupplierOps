import { describe, expect, it } from 'vitest';

import {
  EMPTY_VALUE,
  formatBusinessDate,
  formatDays,
  formatInstant,
  formatNumber,
  formatRatio,
  formatText,
} from './format';

describe('formattazione', () => {
  it('mostra un valore assente come «—», mai come zero', () => {
    expect(formatRatio(null)).toBe(EMPTY_VALUE);
    expect(formatRatio(undefined)).toBe(EMPTY_VALUE);
    expect(formatDays(null)).toBe(EMPTY_VALUE);
    expect(formatNumber(null)).toBe(EMPTY_VALUE);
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
  });

  it('formatta rapporti e giorni con i numeri italiani', () => {
    expect(formatRatio(0.5)).toBe('50,0%');
    expect(formatRatio(0.9567)).toBe('95,7%');
    expect(formatDays(2.25)).toBe('2,3 gg');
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
