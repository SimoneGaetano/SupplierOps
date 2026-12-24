import { describe, expect, it } from 'vitest';

import { parseDecimal, parseInteger } from './numbers';

describe('numeri digitati nei campi', () => {
  it('legge decimali con il punto o con la virgola e li restituisce come numero', () => {
    expect(parseDecimal('12.5')).toBe(12.5);
    expect(parseDecimal('12,5')).toBe(12.5);
    expect(parseDecimal('0,125')).toBe(0.125);
    expect(parseDecimal(' 7 ')).toBe(7);
    expect(parseDecimal('1000')).toBe(1000);
  });

  it('rifiuta testo, numeri negativi e forme non decimali', () => {
    expect(parseDecimal('')).toBeNull();
    expect(parseDecimal('abc')).toBeNull();
    expect(parseDecimal('-1')).toBeNull();
    expect(parseDecimal('1,2,3')).toBeNull();
    expect(parseDecimal('1e3')).toBeNull();
    expect(parseDecimal('12.')).toBeNull();
  });

  it('legge interi non negativi e rifiuta il resto', () => {
    expect(parseInteger('0')).toBe(0);
    expect(parseInteger('10')).toBe(10);
    expect(parseInteger(' 3 ')).toBe(3);
    expect(parseInteger('-1')).toBeNull();
    expect(parseInteger('1.5')).toBeNull();
    expect(parseInteger('tre')).toBeNull();
    expect(parseInteger('')).toBeNull();
  });
});
