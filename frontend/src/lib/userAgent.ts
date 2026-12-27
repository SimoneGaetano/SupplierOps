/**
 * Lettura leggera dello User-Agent per l'elenco delle sessioni attive.
 *
 * Non è un parser completo e non deve esserlo: serve solo a scrivere «Chrome su Windows» invece
 * di una stringa lunga. Quando browser o sistema non si riconoscono, l'etichetta è la stringa
 * originale (troncata): meglio dire «non lo so» che indovinare. Il dato è quello che il browser
 * ha mandato al login o all'ultimo rinnovo; niente è segreto.
 */

interface BrowserRule {
  name: string;
  pattern: RegExp;
}

/** L'ordine conta: Edge e Opera contengono «Chrome» nella loro stringa. */
const BROWSERS: BrowserRule[] = [
  { name: 'Edge', pattern: /Edg(?:iOS|A|)\//i },
  { name: 'Opera', pattern: /OPR\/|Opera/i },
  { name: 'Firefox', pattern: /Firefox\/|FxiOS\//i },
  { name: 'Chrome', pattern: /Chrome\/|CriOS\//i },
  { name: 'Safari', pattern: /Safari\//i },
  { name: 'curl', pattern: /^curl\//i },
];

interface SystemRule {
  name: string;
  pattern: RegExp;
}

/** Anche qui l'ordine conta: Android e iOS contengono «Linux» e «Mac OS X». */
const SYSTEMS: SystemRule[] = [
  { name: 'Android', pattern: /Android/i },
  { name: 'iOS', pattern: /iPhone|iPad|iPod/i },
  { name: 'Windows', pattern: /Windows NT|Windows/i },
  { name: 'macOS', pattern: /Mac OS X|Macintosh/i },
  { name: 'Linux', pattern: /Linux/i },
];

function detect(rules: { name: string; pattern: RegExp }[], value: string): string | null {
  return rules.find((rule) => rule.pattern.test(value))?.name ?? null;
}

/**
 * Etichetta leggibile della sessione: «Chrome su Windows», oppure il solo browser o sistema se
 * l'altro manca, oppure la stringa originale. `null` quando lo User-Agent non c'è.
 */
export function describeUserAgent(userAgent: string | null | undefined): string | null {
  if (!userAgent || userAgent.trim() === '') {
    return null;
  }
  const value = userAgent.trim();
  const browser = detect(BROWSERS, value);
  const system = detect(SYSTEMS, value);
  if (browser && system) {
    return `${browser} su ${system}`;
  }
  if (browser ?? system) {
    return (browser ?? system) as string;
  }
  return value.length > 80 ? `${value.slice(0, 79)}…` : value;
}
