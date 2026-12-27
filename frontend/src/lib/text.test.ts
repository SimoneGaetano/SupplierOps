import { describe, expect, it } from 'vitest';

import { nullIfBlank } from './text';

describe('nullIfBlank', () => {
  it('trasforma vuoto e soli spazi in null', () => {
    expect(nullIfBlank('')).toBeNull();
    expect(nullIfBlank('   ')).toBeNull();
    expect(nullIfBlank(null)).toBeNull();
    expect(nullIfBlank(undefined)).toBeNull();
  });

  it('toglie gli spazi esterni e tiene il testo', () => {
    expect(nullIfBlank('  Milano ')).toBe('Milano');
  });
});
