import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useState, type ReactNode } from 'react';
import { Link, useParams } from 'react-router-dom';

import { getIncident, rejectIncident, resolveIncident } from '../../api/endpoints';
import { usePermissions } from '../../auth/usePermissions';
import { Button } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { DetailItem } from '../../components/ui/DetailItem';
import { IncidentStatusBadge } from '../../components/ui/DocumentStatusBadge';
import { Field } from '../../components/ui/Field';
import { Textarea } from '../../components/ui/Input';
import { BackLink } from '../../components/ui/PageHeader';
import { ProblemAlert } from '../../components/ui/ProblemAlert';
import { DetailSkeleton } from '../../components/ui/Skeleton';
import { formatInstant, formatText } from '../../lib/format';
import { INCIDENT_TYPE } from '../../lib/status';

type ResolutionKind = 'resolve' | 'reject';

/**
 * Dettaglio di una contestazione: riferimenti a ordine e consegna, descrizione, esito.
 *
 * Un incidente aperto si chiude in un senso o nell'altro con una **nota obbligatoria** (la
 * validazione della presenza vive sul server, che risponde `resolution_note_required`; qui si
 * controlla solo che il campo non sia vuoto). Da uno stato chiuso non si torna indietro: per chi
 * legge (VIEWER, ADMIN) non ci sono pulsanti di chiusura.
 */
export function IncidentDetailPage() {
  const { incidentId = '' } = useParams();
  const { canWrite } = usePermissions();
  const queryClient = useQueryClient();
  const [mode, setMode] = useState<ResolutionKind | null>(null);
  const [note, setNote] = useState('');
  const [noteError, setNoteError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);

  const query = useQuery({
    queryKey: ['incident', incidentId],
    queryFn: () => getIncident(incidentId),
    enabled: incidentId !== '',
  });

  if (query.isError) {
    return (
      <div className="space-y-4">
        <BackLink to="/incidents">Incidenti</BackLink>
        <ProblemAlert
          error={query.error}
          title="Impossibile caricare l'incidente"
          onRetry={() => void query.refetch()}
        />
      </div>
    );
  }
  if (query.isLoading || !query.data) {
    return <DetailSkeleton />;
  }

  const incident = query.data;

  const refresh = async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['incident', incident.id] }),
      queryClient.invalidateQueries({ queryKey: ['incidents'] }),
      queryClient.invalidateQueries({ queryKey: ['order-incidents', incident.orderId] }),
    ]);
  };

  const submit = async () => {
    const trimmed = note.trim();
    if (trimmed === '') {
      setNoteError('La nota di chiusura è obbligatoria');
      return;
    }
    if (mode === null) {
      return;
    }
    setNoteError(null);
    setActionError(null);
    setPending(true);
    try {
      if (mode === 'resolve') {
        await resolveIncident(incident.id, trimmed);
      } else {
        await rejectIncident(incident.id, trimmed);
      }
      setMode(null);
      setNote('');
      await refresh();
    } catch (error) {
      setActionError(error);
    } finally {
      setPending(false);
    }
  };

  const actions: ReactNode[] = [];
  if (canWrite && incident.status === 'OPEN') {
    actions.push(
      <Button key="resolve" variant="primary" onClick={() => setMode('resolve')}>
        Segna come risolto
      </Button>,
      <Button key="reject" variant="secondary" onClick={() => setMode('reject')}>
        Respingi
      </Button>,
    );
  }

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <BackLink to="/incidents">Incidenti</BackLink>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="text-2xl font-bold tracking-tight text-text">Incidente</h1>
          <IncidentStatusBadge status={incident.status} />
        </div>
        <p className="text-sm text-text-muted">
          {INCIDENT_TYPE[incident.type]} ·{' '}
          <Link
            to={`/orders/${incident.orderId}`}
            className="font-medium text-primary-ink hover:underline"
          >
            Ordine {incident.orderNumber}
          </Link>
        </p>
      </div>

      {actions.length > 0 && <div className="flex flex-wrap items-center gap-2">{actions}</div>}

      {mode !== null && (
        <Card className="p-4">
          <form
            onSubmit={(event) => {
              event.preventDefault();
              void submit();
            }}
            noValidate
            className="space-y-3"
          >
            <Field
              htmlFor="incident-resolution-note"
              label={
                mode === 'resolve' ? 'Nota di chiusura (risolto)' : 'Nota di chiusura (respinto)'
              }
              error={noteError ?? undefined}
              hint="Obbligatoria: spiega come si è chiuso il problema."
            >
              <Textarea
                id="incident-resolution-note"
                value={note}
                onChange={(event) => setNote(event.target.value)}
                aria-invalid={noteError ? true : undefined}
                aria-describedby={noteError ? 'incident-resolution-note-error' : undefined}
              />
            </Field>
            <div className="flex flex-wrap items-center gap-2">
              <Button type="submit" variant="primary" disabled={pending}>
                {pending
                  ? 'Chiusura in corso…'
                  : mode === 'resolve'
                    ? 'Conferma risoluzione'
                    : 'Conferma rifiuto'}
              </Button>
              <Button
                variant="secondary"
                onClick={() => {
                  setMode(null);
                  setNoteError(null);
                }}
                disabled={pending}
              >
                Annulla
              </Button>
            </div>
          </form>
        </Card>
      )}

      {actionError !== null && (
        <ProblemAlert
          error={actionError}
          title="Operazione non riuscita"
          onRetry={() => {
            setActionError(null);
            void refresh();
          }}
        />
      )}

      <section aria-label="Dati dell'incidente" className="space-y-3">
        <h2 className="text-sm font-semibold text-text">Dati dell&apos;incidente</h2>
        <Card className="p-4 sm:p-5">
          <dl className="grid gap-4 text-sm md:grid-cols-2 lg:grid-cols-3">
            <DetailItem label="Tipo" value={INCIDENT_TYPE[incident.type]} />
            <DetailItem label="Ordine" value={incident.orderNumber} className="font-mono" />
            <DetailItem label="Consegna" value={incident.deliveryId ?? '—'} />
            <DetailItem label="Aperto il" value={formatInstant(incident.openedAt)} />
            <DetailItem label="Aperto da" value={formatText(incident.openedBy)} />
            <DetailItem label="Chiuso il" value={formatInstant(incident.resolvedAt)} />
            <DetailItem label="Chiuso da" value={formatText(incident.resolvedBy)} />
            <DetailItem
              label="Descrizione"
              value={formatText(incident.description)}
              className="md:col-span-2 lg:col-span-3"
            />
            <DetailItem
              label="Nota di chiusura"
              value={formatText(incident.resolutionNote)}
              className="md:col-span-2 lg:col-span-3"
            />
          </dl>
          {incident.deliveryId !== null && (
            <p className="mt-4 text-sm">
              <Link
                to={`/deliveries/${incident.deliveryId}`}
                className="font-medium text-primary-ink hover:underline"
              >
                Apri la consegna contestata
              </Link>
            </p>
          )}
        </Card>
      </section>
    </div>
  );
}
