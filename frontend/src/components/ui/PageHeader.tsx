import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';

import { IconChevronLeft } from './icons';

interface PageHeaderProps {
  title: string;
  description?: string;
  /** Badge o totale accanto al titolo. */
  badge?: ReactNode;
  /** Pulsanti o link a destra (per esempio «Nuovo fornitore» quando arriverà la scrittura). */
  actions?: ReactNode;
}

/** Intestazione comune delle schermate: titolo, descrizione, badge e azioni. */
export function PageHeader({ title, description, badge, actions }: PageHeaderProps) {
  return (
    <div className="flex flex-wrap items-start justify-between gap-3">
      <div>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-bold tracking-tight text-text">{title}</h1>
          {badge}
        </div>
        {description && <p className="mt-1 text-sm text-text-muted">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </div>
  );
}

/** Collegamento di ritorno alla lista, usato in cima ai dettagli. */
export function BackLink({ to, children }: { to: string; children: ReactNode }) {
  return (
    <Link
      to={to}
      className="inline-flex items-center gap-1 text-sm font-medium text-text-muted hover:text-primary-ink"
    >
      <IconChevronLeft className="size-4" />
      {children}
    </Link>
  );
}
