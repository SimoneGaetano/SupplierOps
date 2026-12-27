import type { ButtonHTMLAttributes, ReactNode } from 'react';
import { Link } from 'react-router-dom';

import { cx } from '../../lib/cx';

export type ButtonVariant = 'primary' | 'secondary' | 'ghost';
export type ButtonSize = 'sm' | 'md';

const BASE =
  'inline-flex items-center justify-center gap-2 rounded-lg font-medium transition-colors disabled:cursor-not-allowed disabled:opacity-60';

const VARIANTS: Record<ButtonVariant, string> = {
  // Il rame pieno è riservato all'azione principale della schermata.
  primary: 'bg-primary text-on-primary hover:bg-primary-hover',
  secondary: 'border border-border bg-surface text-text hover:bg-surface-muted',
  ghost: 'text-text-muted hover:bg-surface-muted hover:text-text',
};

const SIZES: Record<ButtonSize, string> = {
  // Su schermo piccolo i pulsanti sono più alti e con testo più grande (si toccano comodamente);
  // da `sm` in su tornano compatti come prima, così il desktop non cambia.
  sm: 'px-3.5 py-2.5 text-base sm:px-2.5 sm:py-1.5 sm:text-xs',
  md: 'px-4 py-3 text-base sm:px-3.5 sm:py-2 sm:text-sm',
};

interface ButtonClassesOptions {
  variant?: ButtonVariant;
  size?: ButtonSize;
  className?: string;
}

/** Classi di un pulsante, con variante e misura. */
function buttonClasses({
  variant = 'secondary',
  size = 'md',
  className,
}: ButtonClassesOptions = {}): string {
  return cx(BASE, VARIANTS[variant], SIZES[size], className);
}

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  size?: ButtonSize;
}

export function Button({ variant, size, className, type = 'button', ...rest }: ButtonProps) {
  return <button type={type} className={buttonClasses({ variant, size, className })} {...rest} />;
}

interface LinkButtonProps {
  to: string;
  variant?: ButtonVariant;
  size?: ButtonSize;
  className?: string;
  children: ReactNode;
}

/** Un collegamento che si presenta come un pulsante: per le azioni che portano a un'altra pagina. */
export function LinkButton({ to, variant, size, className, children }: LinkButtonProps) {
  return (
    <Link to={to} className={buttonClasses({ variant, size, className })}>
      {children}
    </Link>
  );
}
