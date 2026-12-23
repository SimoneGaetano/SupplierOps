import { useCallback, useEffect, useState } from 'react';
import { Outlet } from 'react-router-dom';

import { SearchOverlay } from './SearchOverlay';
import { ServiceWakeNotice } from './ServiceWakeNotice';
import { Sidebar } from './Sidebar';
import { Topbar } from './Topbar';

const SIDEBAR_STORAGE_KEY = 'so-sidebar';

function readCollapsed(): boolean {
  try {
    return window.localStorage.getItem(SIDEBAR_STORAGE_KEY) === 'collapsed';
  } catch {
    return false;
  }
}

function writeCollapsed(collapsed: boolean): void {
  try {
    window.localStorage.setItem(SIDEBAR_STORAGE_KEY, collapsed ? 'collapsed' : 'expanded');
  } catch {
    // Storage non disponibile: la barra resta come la si è lasciata per questa visita.
  }
}

/**
 * Struttura comune delle schermate autenticate: barra laterale, barra in alto con la ricerca,
 * avviso di attesa lunga e il contenuto della pagina (`<Outlet />`).
 *
 * La scorciatoia Ctrl/⌘K apre la ricerca globale da qualunque schermata, senza cambiare pagina;
 * la barra laterale si comprime a sole icone (la scelta resta in `localStorage`) e sotto il
 * breakpoint `lg` diventa un pannello a scomparsa.
 */
export function AppShell() {
  const [collapsed, setCollapsed] = useState(readCollapsed);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [searchOpen, setSearchOpen] = useState(false);

  const toggleCollapsed = useCallback(() => {
    setCollapsed((previous) => {
      const next = !previous;
      writeCollapsed(next);
      return next;
    });
  }, []);

  const openSearch = useCallback(() => setSearchOpen(true), []);
  const closeSearch = useCallback(() => setSearchOpen(false), []);
  const closeDrawer = useCallback(() => setDrawerOpen(false), []);

  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault();
        setSearchOpen(true);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  return (
    <div className="flex min-h-screen bg-canvas">
      <a
        href="#contenuto"
        className="sr-only focus:not-sr-only focus:absolute focus:top-2 focus:left-2 focus:z-50 focus:rounded-lg focus:bg-surface focus:px-3 focus:py-2 focus:text-sm focus:text-text"
      >
        Vai al contenuto
      </a>

      <Sidebar collapsed={collapsed} className="hidden lg:flex" />

      {drawerOpen && (
        <div className="fixed inset-0 z-40 flex h-dvh lg:hidden">
          <div className="absolute inset-0 bg-night/60" onClick={closeDrawer} aria-hidden="true" />
          <Sidebar
            className="relative h-full max-w-[85vw]"
            onNavigate={closeDrawer}
            onClose={closeDrawer}
          />
        </div>
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <Topbar
          onOpenSearch={openSearch}
          onOpenDrawer={() => setDrawerOpen(true)}
          collapsed={collapsed}
          onToggleCollapsed={toggleCollapsed}
        />
        <ServiceWakeNotice />
        <main id="contenuto" className="mx-auto w-full max-w-6xl flex-1 px-4 py-6 lg:px-8">
          <Outlet />
        </main>
      </div>

      <SearchOverlay open={searchOpen} onClose={closeSearch} />
    </div>
  );
}
