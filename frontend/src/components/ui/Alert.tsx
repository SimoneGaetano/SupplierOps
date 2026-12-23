import type { ReactNode } from 'react';

import { cx } from '../../lib/cx';

export type AlertTone = 'danger' | 'warning' | 'info' | 'success';

const TONES: Record<AlertTone, { box: string; icon: string; title: string }> = {
  danger: { box: 'border-danger/40 bg-danger-soft', icon: 'text-danger', title: 'text-danger' },
  warning: {
    box: 'border-warning/40 bg-warning-soft',
    icon: 'text-warning',
    title: 'text-warning',
  },
  info: { box: 'border-info/30 bg-info-soft', icon: 'text-info', title: 'text-info' },
  success: {
    box: 'border-success/30 bg-success-soft',
    icon: 'text-success',
    title: 'text-success',
  },
};

interface AlertProps {
  tone?: AlertTone;
  icon?: ReactNode;
  title?: ReactNode;
  /** Azione a destra (per esempio «Riprova»). */
  action?: ReactNode;
  className?: string;
  children?: ReactNode;
}

/**
 * Riquadro di avviso con icona, titolo e azione.
 *
 * Il colore dice il tono (errore, attenzione, informazione, esito), il testo resta del colore
 * normale: si legge meglio e il colore non è l'unico segnale. `role="alert"` fa annunciare il
 * contenuto ai lettori di schermo appena compare.
 */
export function Alert({ tone = 'info', icon, title, action, className, children }: AlertProps) {
  const palette = TONES[tone];
  return (
    <div role="alert" className={cx('rounded-xl border p-4', palette.box, className)}>
      <div className="flex items-start gap-3">
        {icon && <span className={cx('mt-0.5 shrink-0', palette.icon)}>{icon}</span>}
        <div className="min-w-0 flex-1">
          {title && <p className={cx('text-sm font-semibold', palette.title)}>{title}</p>}
          {children && <div className="mt-1 text-sm text-text">{children}</div>}
        </div>
        {action && <div className="shrink-0">{action}</div>}
      </div>
    </div>
  );
}
