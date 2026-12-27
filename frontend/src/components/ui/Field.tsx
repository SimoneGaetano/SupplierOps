import type { ReactNode } from 'react';

import { cx } from '../../lib/cx';

interface FieldProps {
  /** `id` del controllo: il `<label>` punta qui. */
  htmlFor: string;
  label: string;
  error?: string;
  hint?: string;
  className?: string;
  children: ReactNode;
}

/**
 * Etichetta, controllo e messaggio di errore in un blocco solo.
 *
 * L'etichetta resta sempre visibile (niente segnaposto al posto dell'etichetta) e l'errore compare
 * sotto il campo, con lo stesso id che il controllo dichiara in `aria-describedby`.
 */
export function Field({ htmlFor, label, error, hint, className, children }: FieldProps) {
  return (
    <div className={cx('space-y-2 sm:space-y-1.5', className)}>
      <label htmlFor={htmlFor} className="block text-base font-medium text-text-muted sm:text-xs">
        {label}
      </label>
      {children}
      {error ? (
        <p id={`${htmlFor}-error`} className="text-sm text-danger sm:text-xs">
          {error}
        </p>
      ) : hint ? (
        <p className="text-sm text-text-muted sm:text-xs">{hint}</p>
      ) : null}
    </div>
  );
}
