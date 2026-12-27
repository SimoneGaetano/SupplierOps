import { useState, type ComponentPropsWithRef } from 'react';

import { cx } from '../../lib/cx';
import { IconEye, IconEyeOff } from './icons';
import { CONTROL_CLASSES } from './Input';

interface PasswordInputProps extends Omit<ComponentPropsWithRef<'input'>, 'type'> {
  /** Classi del pulsante dell'occhietto (per esempio i colori del tema fisso del login). */
  toggleClassName?: string;
}

/**
 * Campo password con l'occhietto per mostrarla o nasconderla.
 *
 * È un normale `<input>` con `id`, `name`, `ref` e gli altri attributi inoltrati al campo vero (ci
 * si può attaccare `react-hook-form` come agli altri); accanto c'è un pulsante che alterna
 * `password` e `text`. Parte sempre nascosto; il pulsante dichiara lo stato con `aria-pressed` e
 * cambia etichetta («Mostra password» / «Nascondi password»), così si capisce anche con un lettore
 * di schermo. Il valore non si perde cambiando visibilità.
 */
export function PasswordInput({ className, toggleClassName, ...rest }: PasswordInputProps) {
  const [visible, setVisible] = useState(false);

  return (
    <div className="relative">
      <input
        type={visible ? 'text' : 'password'}
        className={cx(CONTROL_CLASSES, 'pr-14 sm:pr-12', className)}
        {...rest}
      />
      <button
        type="button"
        onClick={() => setVisible((current) => !current)}
        aria-label={visible ? 'Nascondi password' : 'Mostra password'}
        aria-pressed={visible}
        title={visible ? 'Nascondi password' : 'Mostra password'}
        className={cx(
          'absolute inset-y-0 right-0 flex w-14 items-center justify-center rounded-r-lg sm:w-12',
          toggleClassName ?? 'text-text-muted hover:text-text',
        )}
      >
        {visible ? (
          <IconEyeOff className="size-5 sm:size-5" />
        ) : (
          <IconEye className="size-5 sm:size-5" />
        )}
      </button>
    </div>
  );
}
