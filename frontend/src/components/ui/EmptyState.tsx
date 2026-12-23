import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';

import { Button } from './Button';

interface EmptyStateProps {
  icon?: ReactNode;
  title: string;
  description?: string;
  /** Azione principale: un pulsante (`onAction`) oppure un link (`to`). */
  actionLabel?: string;
  onAction?: () => void;
  to?: string;
}

/**
 * Stato vuoto: dice che non ci sono dati e, quando si può, offre il modo per uscirne (per esempio
 * «Rimuovi i filtri»). Un elenco vuoto senza azione lascia l'utente a chiedersi se è un errore.
 */
export function EmptyState({
  icon,
  title,
  description,
  actionLabel,
  onAction,
  to,
}: EmptyStateProps) {
  return (
    <div className="flex flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-border bg-surface px-6 py-12 text-center">
      {icon && <span className="text-text-muted">{icon}</span>}
      <p className="text-sm font-semibold text-text">{title}</p>
      {description && <p className="max-w-md text-sm text-text-muted">{description}</p>}
      {actionLabel && to && (
        <Link to={to} className="mt-1 text-sm font-medium text-primary-ink hover:underline">
          {actionLabel}
        </Link>
      )}
      {actionLabel && onAction && !to && (
        <Button variant="secondary" size="sm" className="mt-1" onClick={onAction}>
          {actionLabel}
        </Button>
      )}
    </div>
  );
}
