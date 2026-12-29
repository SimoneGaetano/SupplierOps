/**
 * Indice delle pagine e delle sezioni dell'applicazione, per la ricerca dalla barra in alto.
 *
 * La ricerca globale dell'API trova i record (fornitori, prodotti, richieste, ordini, incidenti);
 * questo elenco, cercato nel browser, fa trovare anche i posti dell'interfaccia — «impostazioni»,
 * «cambio password», «tema», «utenti» — e porta direttamente alla pagina o alla sezione
 * (`/settings#sicurezza`). Le voci riservate agli amministratori ci sono solo per chi è ADMIN: la
 * regola vera resta comunque sul server.
 */

export interface AppDestination {
  id: string;
  /** Etichetta mostrata nei risultati (e usata per la ricerca). */
  label: string;
  /** Riga di contesto sotto l'etichetta. */
  detail: string;
  /** Indirizzo a cui porta (può avere un'ancora: `/settings#sicurezza`). */
  to: string;
  /** Parole in più con cui cercarla (sinonimi, termini italiani e inglesi). */
  keywords: string;
  /** Voce visibile solo agli amministratori. */
  adminOnly?: boolean;
}

export const APP_DESTINATIONS: AppDestination[] = [
  {
    id: 'home',
    label: 'Panoramica',
    detail: 'Pagina iniziale',
    to: '/',
    keywords: 'home dashboard avvio saluto',
  },
  {
    id: 'suppliers',
    label: 'Fornitori',
    detail: 'Elenco delle anagrafiche',
    to: '/suppliers',
    keywords: 'fornitori supplier anagrafica contatti partita iva',
  },
  {
    id: 'supplier-new',
    label: 'Nuovo fornitore',
    detail: 'Creazione anagrafica',
    to: '/suppliers/new',
    keywords: 'nuovo fornitore crea fornitore',
  },
  {
    id: 'products',
    label: 'Prodotti',
    detail: 'Catalogo articoli',
    to: '/products',
    keywords: 'prodotti catalogo sku articoli',
  },
  {
    id: 'product-new',
    label: 'Nuovo prodotto',
    detail: 'Creazione articolo',
    to: '/products/new',
    keywords: 'nuovo prodotto crea articolo',
  },
  {
    id: 'reports',
    label: 'KPI fornitori',
    detail: 'Indicatori e report',
    to: '/reports',
    keywords: 'kpi report indicatori metriche prestazioni',
  },
  {
    id: 'rfqs',
    label: 'Richieste di offerta',
    detail: 'Elenco delle richieste',
    to: '/rfqs',
    keywords: 'richieste offerta rfq gare',
  },
  {
    id: 'rfq-new',
    label: 'Nuova richiesta di offerta',
    detail: 'Creazione di una bozza',
    to: '/rfqs/new',
    keywords: 'nuova richiesta offerta rfq crea',
  },
  {
    id: 'orders',
    label: 'Ordini',
    detail: "Elenco degli ordini d'acquisto",
    to: '/orders',
    keywords: 'ordini acquisti po purchase order',
  },
  {
    id: 'incidents',
    label: 'Incidenti',
    detail: 'Elenco delle contestazioni',
    to: '/incidents',
    keywords: 'incidenti contestazioni problemi',
  },
  {
    id: 'intake',
    label: 'Intake da PDF',
    detail: "Caricamento di un documento per l'intake (prova locale con n8n)",
    to: '/intake',
    keywords: 'intake pdf documento caricare upload offerta n8n locale',
  },
  {
    id: 'users',
    label: 'Utenti',
    detail: 'Gestione di utenti e ruoli (solo amministratori)',
    to: '/users',
    keywords: 'utenti ruoli amministrazione disattiva utente',
    adminOnly: true,
  },
  {
    id: 'user-new',
    label: 'Nuovo utente',
    detail: 'Creazione di un account (solo amministratori)',
    to: '/users/new',
    keywords: 'nuovo utente crea account',
    adminOnly: true,
  },
  {
    id: 'settings',
    label: 'Account e impostazioni',
    detail: 'Profilo, aspetto, sicurezza',
    to: '/settings',
    keywords: 'impostazioni settings account preferenze',
  },
  {
    id: 'settings-profile',
    label: 'Profilo',
    detail: 'Impostazioni · nome e dati account',
    to: '/settings#profilo',
    keywords: 'profilo nome cognome email ruoli stato',
  },
  {
    id: 'settings-look',
    label: 'Aspetto e interfaccia',
    detail: 'Impostazioni · tema, barra laterale, righe per pagina',
    to: '/settings#aspetto',
    keywords:
      'aspetto interfaccia tema chiaro scuro sistema barra laterale righe per pagina dimensione',
  },
  {
    id: 'settings-password',
    label: 'Cambio password',
    detail: 'Impostazioni · sicurezza',
    to: '/settings#sicurezza',
    keywords: 'password cambio password cambia password sicurezza',
  },
  {
    id: 'settings-sessions',
    label: 'Sessioni attive',
    detail: 'Impostazioni · sicurezza e dispositivi',
    to: '/settings#sicurezza',
    keywords: 'sessioni attive dispositivi disconnetti revoca sicurezza',
  },
];

/** Minuscolo e senza accenti, così «perché» e «perche» si trovano allo stesso modo. */
function normalize(text: string): string {
  return text
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '');
}

/**
 * Voci dell'app che corrispondono al termine cercato: basta un carattere (la ricerca parte dalla
 * prima lettera), ogni parola digitata deve comparire in etichetta, descrizione o parole chiave.
 * Al massimo sei risultati.
 */
export function searchAppDestinations(
  query: string,
  options: { isAdmin: boolean },
): AppDestination[] {
  const normalized = normalize(query.trim());
  if (normalized.length < 1) {
    return [];
  }
  const tokens = normalized.split(/\s+/).filter(Boolean);
  return APP_DESTINATIONS.filter((destination) => !destination.adminOnly || options.isAdmin)
    .filter((destination) => {
      const haystack = normalize(
        `${destination.label} ${destination.detail} ${destination.keywords}`,
      );
      return tokens.every((token) => haystack.includes(token));
    })
    .slice(0, 6);
}
