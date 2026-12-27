import { Link } from 'react-router-dom';

import { Logo } from '../brand/Logo';
import { IconMenu, IconSearch, IconSidebar } from '../ui/icons';
import { ThemeSwitcher } from '../ui/ThemeSwitcher';

interface TopbarProps {
  onOpenSearch: () => void;
  /** Su schermo stretto apre il menu a scomparsa. */
  onOpenDrawer: () => void;
  collapsed: boolean;
  onToggleCollapsed: () => void;
}

function shortcutLabel(): string {
  const isApple =
    typeof navigator !== 'undefined' && /Mac|iPhone|iPad|iPod/i.test(navigator.userAgent);
  return isApple ? '⌘K' : 'Ctrl K';
}

/**
 * Barra in alto delle schermate autenticate: marchio su schermo stretto (dove la barra laterale è
 * un pannello a scomparsa), menu, apertura della ricerca globale (con la scorciatoia Ctrl/⌘K), su
 * schermo largo il comando per comprimere la barra laterale e, in fondo a destra, il selettore del
 * tema (sole, luna, schermo: solo icone). Da `lg` in su il marchio sta in cima alla barra laterale:
 * il logo a colori resta comunque in alto a sinistra in ogni schermata.
 *
 * Il pulsante della ricerca non è un campo: scrivere lì dentro sposterebbe il fuoco a ogni
 * risultato; il campo vive nel pannello che si apre.
 */
export function Topbar({ onOpenSearch, onOpenDrawer, collapsed, onToggleCollapsed }: TopbarProps) {
  const shortcut = shortcutLabel();

  return (
    <header className="sticky top-0 z-30 flex items-center gap-3 border-b border-border bg-canvas/90 px-4 py-3 backdrop-blur lg:px-8">
      <button
        type="button"
        onClick={onOpenDrawer}
        aria-label="Apri il menu"
        className="rounded-lg border border-border bg-surface p-2.5 text-text-muted hover:bg-surface-muted hover:text-text sm:p-2 lg:hidden"
      >
        <IconMenu className="size-4" />
      </button>

      <Link to="/" aria-label="SupplierOps — Panoramica" className="shrink-0 rounded-md lg:hidden">
        <Logo className="h-7 w-auto" />
      </Link>

      <button
        type="button"
        onClick={onToggleCollapsed}
        aria-label={collapsed ? 'Espandi la barra laterale' : 'Comprimi la barra laterale'}
        title={collapsed ? 'Espandi la barra laterale' : 'Comprimi la barra laterale'}
        className="hidden rounded-lg border border-border bg-surface p-2 text-text-muted hover:bg-surface-muted hover:text-text lg:inline-flex"
      >
        <IconSidebar className="size-4" />
      </button>

      <button
        type="button"
        onClick={onOpenSearch}
        aria-label="Apri la ricerca globale"
        className="flex min-w-0 flex-1 items-center gap-2 rounded-lg border border-border bg-surface px-3 py-2.5 text-left text-base text-text-muted hover:bg-surface-muted hover:text-text sm:max-w-xl sm:py-2 sm:text-sm"
      >
        <IconSearch className="size-4 shrink-0" />
        <span className="hidden truncate sm:inline">
          Cerca fornitori, prodotti, richieste, ordini, incidenti, impostazioni…
        </span>
        <kbd className="ml-auto hidden shrink-0 rounded border border-border bg-surface-muted px-1.5 py-0.5 font-sans text-[10px] text-text-muted sm:inline">
          {shortcut}
        </kbd>
      </button>

      <ThemeSwitcher className="ml-auto" />
    </header>
  );
}
