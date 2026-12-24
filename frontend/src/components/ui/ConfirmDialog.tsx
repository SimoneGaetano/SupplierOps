import { useEffect, useId } from 'react';

import { Button } from './Button';

interface ConfirmDialogProps {
  open: boolean;
  title: string;
  message: string;
  confirmLabel: string;
  /** Etichetta del pulsante che rinuncia (predefinita: «Annulla»). */
  cancelLabel?: string;
  /** Operazione in corso: i pulsanti si disabilitano, Esc non chiude. */
  pending?: boolean;
  onConfirm: () => void;
  onClose: () => void;
}

/**
 * Conferma per le azioni irreversibili (invio, chiusura, annullamento, presentazione, selezione,
 * approvazione): un pannello sopra la pagina che ripete cosa sta per succedere e chiede un secondo
 * clic. Non è una finestra del browser (`window.confirm` non è accessibile né traducibile): è un
 * `role="dialog"` con titolo, messaggio leggibile e due pulsanti espliciti, chiuso da Esc, dal
 * pulsante di rinuncia o cliccando fuori. Il fuoco parte dal pulsante che rinuncia, il più sicuro.
 */
export function ConfirmDialog({
  open,
  title,
  message,
  confirmLabel,
  cancelLabel = 'Annulla',
  pending = false,
  onConfirm,
  onClose,
}: ConfirmDialogProps) {
  const titleId = useId();
  const messageId = useId();

  useEffect(() => {
    if (!open || pending) {
      return;
    }
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        onClose();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open, pending, onClose]);

  if (!open) {
    return null;
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-night/60 px-4 backdrop-blur-sm">
      <div className="absolute inset-0" onClick={onClose} aria-hidden="true" />
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        aria-describedby={messageId}
        className="relative w-full max-w-md rounded-xl border border-border bg-surface p-5 shadow-2xl"
      >
        <h2 id={titleId} className="text-base font-semibold text-text">
          {title}
        </h2>
        <p id={messageId} className="mt-2 text-sm text-text-muted">
          {message}
        </p>
        <div className="mt-5 flex flex-wrap justify-end gap-2">
          <Button variant="secondary" onClick={onClose} disabled={pending} autoFocus>
            {cancelLabel}
          </Button>
          <Button variant="primary" onClick={onConfirm} disabled={pending}>
            {pending ? 'Operazione in corso…' : confirmLabel}
          </Button>
        </div>
      </div>
    </div>
  );
}
