import type { InputHTMLAttributes, SelectHTMLAttributes, TextareaHTMLAttributes } from 'react';

import { cx } from '../../lib/cx';

/**
 * Aspetto comune dei campi di inserimento.
 *
 * Su schermo piccolo i campi sono decisamente più grandi — `px-3.5 py-3` e testo da 18 px
 * (`text-lg`) —: si toccano e si leggono senza sforzo e iOS non ingrandisce al fuoco. Da `sm` in su
 * tornano quelli di sempre (`sm:px-3 sm:py-2 sm:text-sm`), quindi il desktop non cambia.
 */
export const CONTROL_CLASSES =
  'w-full rounded-lg border border-border bg-surface px-3.5 py-3 text-lg text-text placeholder:text-text-muted disabled:cursor-not-allowed disabled:opacity-60 sm:px-3 sm:py-2 sm:text-sm';

export function Input({ className, ...rest }: InputHTMLAttributes<HTMLInputElement>) {
  return <input className={cx(CONTROL_CLASSES, className)} {...rest} />;
}

export function Select({ className, ...rest }: SelectHTMLAttributes<HTMLSelectElement>) {
  return <select className={cx(CONTROL_CLASSES, 'pr-8', className)} {...rest} />;
}

export function Textarea({ className, ...rest }: TextareaHTMLAttributes<HTMLTextAreaElement>) {
  return (
    <textarea
      className={cx(CONTROL_CLASSES, 'min-h-32 resize-y sm:min-h-24', className)}
      {...rest}
    />
  );
}
