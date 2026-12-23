import type { HTMLAttributes, ReactNode } from 'react';

import { cx } from '../../lib/cx';

/** Superficie di base: bordo tenue, angoli morbidi, sfondo `surface`. */
export function Card({ className, ...rest }: HTMLAttributes<HTMLDivElement>) {
  return <div className={cx('rounded-xl border border-border bg-surface', className)} {...rest} />;
}

interface CardHeaderProps {
  title: ReactNode;
  description?: ReactNode;
  action?: ReactNode;
  className?: string;
}

/** Intestazione di una scheda: titolo, eventuale descrizione e un'azione a destra. */
export function CardHeader({ title, description, action, className }: CardHeaderProps) {
  return (
    <div className={cx('flex flex-wrap items-start justify-between gap-3', className)}>
      <div>
        <h2 className="text-sm font-semibold text-text">{title}</h2>
        {description && <p className="mt-0.5 text-xs text-text-muted">{description}</p>}
      </div>
      {action}
    </div>
  );
}
