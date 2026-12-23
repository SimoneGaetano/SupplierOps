import { ApiError } from '../../api/client';
import { Button } from './Button';
import { Alert } from './Alert';
import { IconAlert, IconRefresh } from './icons';
import { VersionConflict } from './VersionConflict';

interface ProblemAlertProps {
  error: unknown;
  /** Titolo mostrato sopra il messaggio dell'API. */
  title?: string;
  /** Se c'è, compare il pulsante «Riprova». */
  onRetry?: () => void;
}

/**
 * Errore dell'API nel formato `ProblemDetail`: messaggio leggibile, **codice vero** e «Riprova».
 *
 * Il codice (`not_found`, `internal_error`, `validation_failed`, …) è quello che il server manda:
 * serve a chi sviluppa e a chi assiste, quindi si mostra in piccolo, copiabile, senza invadere.
 * Un conflitto di versione (`version_conflict`) non è un errore di rete ma una modifica fatta da
 * qualcun altro nel frattempo: ha un riquadro suo che invita a ricaricare i dati.
 */
export function ProblemAlert({ error, title, onRetry }: ProblemAlertProps) {
  const apiError = error instanceof ApiError ? error : null;

  if (apiError?.code === 'version_conflict') {
    return <VersionConflict detail={apiError.detail} onReload={onRetry} />;
  }

  const detail = apiError?.detail ?? 'Si è verificato un errore imprevisto.';

  return (
    <Alert
      tone="danger"
      icon={<IconAlert className="size-5" />}
      title={title ?? 'Non è stato possibile completare la richiesta'}
      action={
        onRetry && (
          <Button variant="secondary" size="sm" onClick={onRetry}>
            <IconRefresh className="size-4" />
            Riprova
          </Button>
        )
      }
    >
      <p>{detail}</p>
      {apiError?.code && (
        <p className="mt-1 text-xs text-text-muted">
          Codice: <code className="font-mono">{apiError.code}</code>
        </p>
      )}
      {apiError?.errors && apiError.errors.length > 0 && (
        <ul className="mt-2 list-disc space-y-0.5 pl-5">
          {apiError.errors.map((fieldError) => (
            <li key={`${fieldError.field}-${fieldError.message}`}>
              <span className="font-medium">{fieldError.field}</span>: {fieldError.message}
            </li>
          ))}
        </ul>
      )}
    </Alert>
  );
}
