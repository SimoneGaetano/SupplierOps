import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';

import { listSessions, revokeOtherSessions, revokeSession } from '../../api/endpoints';
import type { SessionResponse } from '../../api/types';
import { Badge } from '../../components/ui/Badge';
import { Button } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { ConfirmDialog } from '../../components/ui/ConfirmDialog';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';
import { formatInstant } from '../../lib/format';
import { describeUserAgent } from '../../lib/userAgent';
import { PasswordForm } from './PasswordForm';

const SESSIONS_QUERY_KEY = ['sessions'];

type DialogState = { kind: 'one'; session: SessionResponse } | { kind: 'others' } | null;

/**
 * Sicurezza: cambio password e sessioni attive.
 *
 * Le sessioni sono quelle vere del backend (una per login/dispositivo, con data di apertura,
 * ultimo uso e scadenza). La sessione da cui si sta guardando la pagina è segnata «Questa
 * sessione» e non ha il tasto di revoca: chiuderla da qui non avrebbe senso (si usa «Esci»). Le
 * altre si revocano una alla volta o tutte insieme, sempre dopo una conferma.
 */
export function SecuritySection() {
  const queryClient = useQueryClient();
  const sessions = useQuery({ queryKey: SESSIONS_QUERY_KEY, queryFn: listSessions });
  const [dialog, setDialog] = useState<DialogState>(null);
  const [pending, setPending] = useState(false);
  const [actionError, setActionError] = useState<unknown>(null);

  const labelOf = (session: SessionResponse) =>
    describeUserAgent(session.userAgent) ?? 'Dispositivo sconosciuto';

  const confirm = async () => {
    if (!dialog) {
      return;
    }
    setPending(true);
    setActionError(null);
    try {
      if (dialog.kind === 'one') {
        await revokeSession(dialog.session.id);
      } else {
        await revokeOtherSessions();
      }
      setDialog(null);
      await queryClient.invalidateQueries({ queryKey: SESSIONS_QUERY_KEY });
    } catch (caught) {
      setDialog(null);
      setActionError(caught);
    } finally {
      setPending(false);
    }
  };

  const list = sessions.data ?? [];
  const otherCount = list.filter((session) => !session.current).length;

  return (
    <section id="sicurezza" aria-label="Sicurezza" className="scroll-mt-24 space-y-3">
      <h2 className="text-sm font-semibold text-text">Sicurezza</h2>

      <Card className="space-y-4 p-4 sm:p-5">
        <h3 className="text-sm font-semibold text-text">Cambio password</h3>
        <PasswordForm />
      </Card>

      <Card className="space-y-4 p-4 sm:p-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="text-sm font-semibold text-text">Sessioni attive</h3>
          <Button
            variant="secondary"
            size="sm"
            disabled={otherCount === 0 || pending}
            onClick={() => setDialog({ kind: 'others' })}
          >
            Disconnetti tutti gli altri dispositivi
          </Button>
        </div>

        {sessions.isError && (
          <ProblemAlert
            error={sessions.error}
            title="Impossibile caricare le sessioni"
            onRetry={() => void sessions.refetch()}
          />
        )}
        {sessions.isLoading && <DetailSkeleton />}

        {sessions.data && list.length === 0 && (
          <p className="text-sm text-text-muted">
            Nessuna sessione attiva da mostrare: può succedere subito dopo un cambio password, che
            chiude tutte le sessioni.
          </p>
        )}

        {list.length > 0 && (
          <ul className="divide-y divide-border">
            {list.map((session) => {
              const label = labelOf(session);
              return (
                <li
                  key={session.id}
                  className="flex flex-wrap items-start justify-between gap-3 py-3"
                >
                  <div className="min-w-0 space-y-1">
                    <p className="flex flex-wrap items-center gap-2 text-sm font-medium text-text">
                      {label}
                      {session.current && <Badge tone="primary">Questa sessione</Badge>}
                    </p>
                    <dl className="grid gap-x-6 gap-y-1 text-xs text-text-muted md:grid-cols-3">
                      <div>
                        <dt className="inline">Aperta il </dt>
                        <dd className="inline">{formatInstant(session.createdAt)}</dd>
                      </div>
                      <div>
                        <dt className="inline">Ultimo uso </dt>
                        <dd className="inline">{formatInstant(session.lastUsedAt)}</dd>
                      </div>
                      <div>
                        <dt className="inline">Scade il </dt>
                        <dd className="inline">{formatInstant(session.expiresAt)}</dd>
                      </div>
                    </dl>
                  </div>
                  {!session.current && (
                    <Button
                      variant="ghost"
                      size="sm"
                      aria-label={`Revoca sessione: ${label}`}
                      onClick={() => setDialog({ kind: 'one', session })}
                    >
                      Revoca
                    </Button>
                  )}
                </li>
              );
            })}
          </ul>
        )}

        <p className="text-xs text-text-muted">
          Revocare una sessione chiude quel dispositivo: il suo rinnovo non funziona più e, se era
          aperto, l&apos;accesso scade entro 15 minuti.
        </p>
      </Card>

      {actionError !== null && (
        <ProblemAlert error={actionError} title="Operazione sulle sessioni non riuscita" />
      )}

      <ConfirmDialog
        open={dialog !== null}
        title={
          dialog?.kind === 'others'
            ? 'Disconnettere tutti gli altri dispositivi?'
            : 'Revocare la sessione?'
        }
        message={
          dialog?.kind === 'others'
            ? `Verranno chiuse ${otherCount} sessioni: resterà aperta solo questa.`
            : dialog?.kind === 'one'
              ? `L'accesso da ${labelOf(dialog.session)} verrà chiuso: quel dispositivo dovrà accedere di nuovo.`
              : ''
        }
        confirmLabel={dialog?.kind === 'others' ? 'Disconnetti gli altri' : 'Revoca sessione'}
        cancelLabel="Non revocare"
        pending={pending}
        onConfirm={() => void confirm()}
        onClose={() => setDialog(null)}
      />
    </section>
  );
}
