/**
 * Formattazione per lo schermo.
 *
 * Due famiglie di date, trattate in modo diverso:
 * - le date di business (`LocalDate`, `2026-12-31`) si mostrano come sono, `gg/mm/aaaa`, senza
 *   passare da un `Date`: convertirle userebbe il fuso del browser e potrebbe spostarle di un giorno;
 * - gli istanti (`Instant`, con la `Z`) sono momenti nel tempo e si mostrano nel fuso locale del
 *   browser.
 *
 * Un valore assente (`null`) si mostra come "—", mai come zero: "nessun dato" e "valore zero" sono
 * cose diverse.
 */

export const EMPTY_VALUE = '—';

const numberFormat = new Intl.NumberFormat('it-IT', {
  minimumFractionDigits: 1,
  maximumFractionDigits: 1,
});

function isMissing(value: number | null | undefined): value is null | undefined {
  return value === null || value === undefined || Number.isNaN(value);
}

/** Rapporto fra 0 e 1 (per esempio on-time) mostrato in percentuale; `null` → "—". */
export function formatRatio(value: number | null | undefined): string {
  if (isMissing(value)) {
    return EMPTY_VALUE;
  }
  return `${numberFormat.format(value * 100)}%`;
}

/** Giorni medi (per esempio lead time) con un decimale; `null` → "—". */
export function formatDays(value: number | null | undefined): string {
  if (isMissing(value)) {
    return EMPTY_VALUE;
  }
  return `${numberFormat.format(value)} gg`;
}

/** Conteggio intero o frazione già pronta; `null` → "—". */
export function formatNumber(value: number | null | undefined): string {
  if (isMissing(value)) {
    return EMPTY_VALUE;
  }
  return numberFormat.format(value);
}

const integerFormat = new Intl.NumberFormat('it-IT', { maximumFractionDigits: 0 });

/** Conteggio intero (ordini, righe, incidenti): nessun decimale; `null` → "—". */
export function formatInteger(value: number | null | undefined): string {
  if (isMissing(value)) {
    return EMPTY_VALUE;
  }
  return integerFormat.format(value);
}

const quantityFormat = new Intl.NumberFormat('it-IT', { maximumFractionDigits: 4 });

/**
 * Importo in valuta (`1234.5` → `1.234,50 €`); `null` → "—".
 *
 * Il valore resta un numero: la valuta arriva dal documento (in v1 sempre `EUR`) e la formattazione
 * italiana con la virgola è solo presentazione.
 */
export function formatMoney(value: number | null | undefined, currency = 'EUR'): string {
  if (isMissing(value)) {
    return EMPTY_VALUE;
  }
  try {
    return new Intl.NumberFormat('it-IT', { style: 'currency', currency }).format(value);
  } catch {
    // Valuta non riconosciuta da Intl: meglio il numero con il codice che un errore in pagina.
    return `${quantityFormat.format(value)} ${currency}`;
  }
}

/** Quantità con al massimo quattro decimali, senza zeri inutili; `null` → "—". */
export function formatQuantity(value: number | null | undefined): string {
  if (isMissing(value)) {
    return EMPTY_VALUE;
  }
  return quantityFormat.format(value);
}

/** Testo facoltativo: vuoto o assente → "—". */
export function formatText(value: string | null | undefined): string {
  if (value === null || value === undefined || value.trim() === '') {
    return EMPTY_VALUE;
  }
  return value;
}

/** Data di business ISO (`2026-12-31`) → `31/12/2026`, senza conversione di fuso. */
export function formatBusinessDate(value: string | null | undefined): string {
  if (!value) {
    return EMPTY_VALUE;
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(value);
  if (!match) {
    return value;
  }
  return `${match[3]}/${match[2]}/${match[1]}`;
}

/** Istante ISO (`2026-12-31T10:15:00Z`) → data e ora nel fuso locale del browser. */
export function formatInstant(value: string | null | undefined): string {
  if (!value) {
    return EMPTY_VALUE;
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleString('it-IT', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  });
}
