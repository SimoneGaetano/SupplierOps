import { describe, expect, it } from 'vitest';

import { describeUserAgent } from './userAgent';

describe('describeUserAgent', () => {
  it('riconosce browser e sistema operativo più comuni', () => {
    expect(
      describeUserAgent('Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0 Safari/537.36'),
    ).toBe('Chrome su Windows');
    expect(
      describeUserAgent('Mozilla/5.0 (X11; Linux x86_64; rv:121.0) Gecko/20100101 Firefox/121.0'),
    ).toBe('Firefox su Linux');
    expect(
      describeUserAgent('Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) Safari/605.1.15'),
    ).toBe('Safari su macOS');
    // Edge contiene «Chrome» e «Safari» nella sua stringa: deve vincere Edge.
    expect(
      describeUserAgent(
        'Mozilla/5.0 (Windows NT 10.0) AppleWebKit/537.36 Chrome/120.0 Safari/537.36 Edg/120.0',
      ),
    ).toBe('Edge su Windows');
  });

  it('senza un riconoscimento chiaro mostra la stringa originale troncata, mai un’ipotesi', () => {
    expect(describeUserAgent(null)).toBeNull();
    expect(describeUserAgent('   ')).toBeNull();
    expect(describeUserAgent('DispositivoMisterioso/9.0')).toBe('DispositivoMisterioso/9.0');
    expect(describeUserAgent('x'.repeat(120))?.length).toBe(80);
  });
});
