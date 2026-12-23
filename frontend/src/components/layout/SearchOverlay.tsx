import { useEffect } from 'react';

import { SearchPanel } from '../search/SearchPanel';
import { IconClose } from '../ui/icons';

interface SearchOverlayProps {
  open: boolean;
  onClose: () => void;
}

/**
 * Pannello della ricerca globale (Ctrl/⌘K): si apre sopra la schermata corrente senza lasciarla.
 *
 * Si chiude con Esc, con il pulsante di chiusura, cliccando fuori o scegliendo un risultato;
 * il campo ha il fuoco appena il pannello compare. Non è una pagina: la ricerca attraversa tutta
 * l'applicazione, quindi vive sopra di essa.
 */
export function SearchOverlay({ open, onClose }: SearchOverlayProps) {
  useEffect(() => {
    if (!open) {
      return;
    }
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, onClose]);

  if (!open) {
    return null;
  }

  return (
    <div className="fixed inset-0 z-50 flex items-start justify-center bg-night/60 px-4 pt-[10vh] backdrop-blur-sm">
      <div className="absolute inset-0" onClick={onClose} aria-hidden="true" />
      <div
        role="dialog"
        aria-modal="true"
        aria-label="Ricerca globale"
        className="relative w-full max-w-2xl rounded-xl border border-border bg-surface p-4 shadow-2xl"
      >
        <div className="mb-3 flex items-center justify-between gap-3">
          <p className="text-sm font-semibold text-text">Ricerca globale</p>
          <div className="flex items-center gap-2">
            <kbd className="rounded border border-border bg-surface-muted px-1.5 py-0.5 font-sans text-[10px] text-text-muted">
              Esc
            </kbd>
            <button
              type="button"
              onClick={onClose}
              aria-label="Chiudi la ricerca"
              className="rounded-md p-1 text-text-muted hover:bg-surface-muted hover:text-text"
            >
              <IconClose className="size-4" />
            </button>
          </div>
        </div>
        <div className="max-h-[70vh] overflow-y-auto">
          <SearchPanel autoFocus onNavigate={onClose} showFullSearchLink />
        </div>
      </div>
    </div>
  );
}
