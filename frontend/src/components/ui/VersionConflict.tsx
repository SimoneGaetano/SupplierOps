import { Button } from './Button';
import { Alert } from './Alert';
import { IconConflict, IconRefresh } from './icons';

interface VersionConflictProps {
  /** Messaggio del server; senza, si usa il testo predefinito. */
  detail?: string;
  /** Ricarica i dati dal server. */
  onReload?: () => void;
}

/**
 * Conflitto di versione (`409 version_conflict`): qualcun altro ha modificato il record dopo il
 * nostro caricamento. Non si riprova alla cieca: si ricarica il dato e si rifà la modifica.
 *
 * In M13 le schermate sono in sola lettura, quindi il riquadro non è ancora raggiungibile da una
 * modifica; il componente è pronto per i form transazionali (la prima sarà la parte 2
 * dell'interfaccia) e `ProblemAlert` lo mostra da solo quando arriva quel codice.
 */
export function VersionConflict({ detail, onReload }: VersionConflictProps) {
  return (
    <Alert
      tone="warning"
      icon={<IconConflict className="size-5" />}
      title="Dati modificati da un altro utente"
      action={
        onReload && (
          <Button variant="primary" size="sm" onClick={onReload}>
            <IconRefresh className="size-4" />
            Ricarica dati
          </Button>
        )
      }
    >
      <p>
        {detail ??
          'Questa risorsa è stata modificata dopo il tuo ultimo caricamento: le modifiche non possono essere salvate nella versione attuale.'}
      </p>
      <p className="mt-1 text-xs text-text-muted">
        Codice: <code className="font-mono">version_conflict</code>
      </p>
    </Alert>
  );
}
