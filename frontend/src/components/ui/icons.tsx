import type { SVGProps } from 'react';

/**
 * Icone dell'interfaccia: SVG inline a tratto, `currentColor`, spessore 1,75 px.
 *
 * Niente libreria di icone (peso, coerenza, una richiesta di rete in meno): sono pochi simboli
 * disegnati a mano su una griglia di 24. Ereditano il colore del testo (`currentColor`) e sono
 * decorative per chi legge con un lettore di schermo (`aria-hidden`): l'etichetta sta sempre
 * accanto, come testo o come `aria-label` del pulsante.
 */

type IconProps = SVGProps<SVGSVGElement>;

function Icon({ children, ...props }: IconProps) {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={1.75}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
      {...props}
    >
      {children}
    </svg>
  );
}

/** Panoramica: casa. */
export function IconHome(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M4 10.5 12 4l8 6.5V20a1 1 0 0 1-1 1h-4v-6h-6v6H5a1 1 0 0 1-1-1z" />
    </Icon>
  );
}

/** Fornitori: fabbrica con due capannoni. */
export function IconSuppliers(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M3 21V9l5 3V9l5 3V9l5 3v9z" />
      <path d="M18 12h3v9" />
      <path d="M7 17h2M12 17h2" />
    </Icon>
  );
}

/** Prodotti: cubo (lo stesso simbolo del marchio). */
export function IconProducts(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M12 3.5 20 8v8l-8 4.5L4 16V8z" />
      <path d="M4 8l8 4.5L20 8" />
      <path d="M12 12.5V20.5" />
    </Icon>
  );
}

/** KPI: tre colonne ordinate. */
export function IconChart(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M4 20V4" />
      <path d="M8.5 20v-6M13 20V9M17.5 20v-4" />
    </Icon>
  );
}

/** Ricerca: lente. */
export function IconSearch(props: IconProps) {
  return (
    <Icon {...props}>
      <circle cx="11" cy="11" r="6.5" />
      <path d="m16 16 4.5 4.5" />
    </Icon>
  );
}

/** Tema chiaro: sole. */
export function IconSun(props: IconProps) {
  return (
    <Icon {...props}>
      <circle cx="12" cy="12" r="4" />
      <path d="M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6l1.4 1.4M17 17l1.4 1.4M18.4 5.6 17 7M7 17l-1.4 1.4" />
    </Icon>
  );
}

/** Tema scuro: luna. */
export function IconMoon(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M20 14.5A8 8 0 0 1 9.5 4a8.2 8.2 0 1 0 10.5 10.5" />
    </Icon>
  );
}

/** Tema di sistema: schermo. */
export function IconMonitor(props: IconProps) {
  return (
    <Icon {...props}>
      <rect x="3" y="4.5" width="18" height="12" rx="2" />
      <path d="M9 20h6M12 16.5V20" />
    </Icon>
  );
}

/** Uscita. */
export function IconLogout(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M15 4h3a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-3" />
      <path d="M10 8l-4 4 4 4" />
      <path d="M6 12h9" />
    </Icon>
  );
}

/** Menu (schermo stretto): tre righe. */
export function IconMenu(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M4 7h16M4 12h16M4 17h16" />
    </Icon>
  );
}

/** Barra laterale: riquadro con colonna. */
export function IconSidebar(props: IconProps) {
  return (
    <Icon {...props}>
      <rect x="3" y="4" width="18" height="16" rx="2" />
      <path d="M9 4v16" />
    </Icon>
  );
}

export function IconChevronLeft(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="m14 6-6 6 6 6" />
    </Icon>
  );
}

export function IconChevronRight(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="m10 6 6 6-6 6" />
    </Icon>
  );
}

export function IconClose(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="m6 6 12 12M18 6 6 18" />
    </Icon>
  );
}

/** Errore: triangolo con punto esclamativo. */
export function IconAlert(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M12 4.5 21 20H3z" />
      <path d="M12 10v4M12 17h.01" />
    </Icon>
  );
}

/** Informazione: cerchio con «i». */
export function IconInfo(props: IconProps) {
  return (
    <Icon {...props}>
      <circle cx="12" cy="12" r="8.5" />
      <path d="M12 11v6M12 8h.01" />
    </Icon>
  );
}

/** Riprova / ricarica: freccia circolare. */
export function IconRefresh(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M20 12a8 8 0 1 1-2.6-5.9" />
      <path d="M20 4.5V10h-5.5" />
    </Icon>
  );
}

/** Conflitto di versione: due frecce che si incrociano. */
export function IconConflict(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M4 8h5l6 8h5" />
      <path d="m17 13 3 3-3 3" />
      <path d="M4 16h5l1.6-2.2" />
      <path d="m17 5 3 3-3 3" />
    </Icon>
  );
}

/** Nessun risultato: lente con segno meno. */
export function IconSearchEmpty(props: IconProps) {
  return (
    <Icon {...props}>
      <circle cx="11" cy="11" r="6.5" />
      <path d="m16 16 4.5 4.5" />
      <path d="M8.5 11h5" />
    </Icon>
  );
}

/** Richieste di offerta: documento con righe. */
export function IconRfq(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M6 3.5h8l4 4V20a.5.5 0 0 1-.5.5h-11A.5.5 0 0 1 6 20z" />
      <path d="M14 3.5V8h4" />
      <path d="M9 12h6M9 15.5h6" />
    </Icon>
  );
}

/** Ordini: documento con il segno di presa in carico. */
export function IconOrders(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M6 3.5h12v17l-2-1.4-2 1.4-2-1.4-2 1.4-2-1.4z" />
      <path d="m8.75 10.5 2.25 2.25L15.25 8.5" />
    </Icon>
  );
}

/** Aggiungi: più. */
export function IconPlus(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M12 5v14M5 12h14" />
    </Icon>
  );
}

/** Rimuovi: meno. */
export function IconMinus(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M5 12h14" />
    </Icon>
  );
}

/** Incidenti: triangolo di attenzione con punto esclamativo. */
export function IconIncidents(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M12 4.5 21 19.5H3z" />
      <path d="M12 10v4.5M12 17h.01" />
    </Icon>
  );
}

/** Consegne: camion con il carico. */
export function IconDelivery(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M3 6.5h10.5v10H3z" />
      <path d="M13.5 10h4l3 3v3.5h-7z" />
      <circle cx="7" cy="18" r="1.8" />
      <circle cx="17" cy="18" r="1.8" />
    </Icon>
  );
}

/** Utenti: due persone. */
export function IconUsers(props: IconProps) {
  return (
    <Icon {...props}>
      <circle cx="9" cy="8.5" r="3.2" />
      <path d="M3.5 19.5c0-3 2.5-5 5.5-5s5.5 2 5.5 5" />
      <path d="M16 5.6a3.2 3.2 0 0 1 0 5.8" />
      <path d="M17.5 14.8c1.8.6 3 2.3 3 4.7" />
    </Icon>
  );
}

/** Intake da PDF: documento con freccia di caricamento. */
export function IconUpload(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M6 3.5h8l4 4V20a.5.5 0 0 1-.5.5h-11A.5.5 0 0 1 6 20z" />
      <path d="M14 3.5V8h4" />
      <path d="M12 17v-6M9.5 13.5 12 11l2.5 2.5" />
    </Icon>
  );
}

/** Password: chiave. */
export function IconKey(props: IconProps) {
  return (
    <Icon {...props}>
      <circle cx="8" cy="15.5" r="3.5" />
      <path d="m10.5 13 8-8" />
      <path d="m15.5 8 2.5 2.5" />
      <path d="m18 5.5 2 2" />
    </Icon>
  );
}

/** Occhio aperto: il campo password è in chiaro. */
export function IconEye(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12Z" />
      <circle cx="12" cy="12" r="3" />
    </Icon>
  );
}

/** Occhio barrato: la password è nascosta. */
export function IconEyeOff(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12Z" />
      <circle cx="12" cy="12" r="3" />
      <path d="m4 4 16 16" />
    </Icon>
  );
}

/** Invia: freccia verso l'alto, come la barra di composizione. */
export function IconSend(props: IconProps) {
  return (
    <Icon {...props}>
      <path d="M12 19V5" />
      <path d="m6 11 6-6 6 6" />
    </Icon>
  );
}
