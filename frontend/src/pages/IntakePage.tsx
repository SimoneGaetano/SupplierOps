import { useQuery } from '@tanstack/react-query';
import { useEffect, useState, type ChangeEvent, type FormEvent } from 'react';
import { Link } from 'react-router-dom';

import { getIntakeBridgeStatus } from '../api/endpoints';
import { usePermissions } from '../auth/usePermissions';
import { PdfScanLoader } from '../components/intake/PdfScanLoader';
import { Alert } from '../components/ui/Alert';
import { Button } from '../components/ui/Button';
import { Card, CardHeader } from '../components/ui/Card';
import { Field } from '../components/ui/Field';
import { IconInfo, IconUpload } from '../components/ui/icons';
import { PageHeader } from '../components/ui/PageHeader';
import { ProblemAlert } from '../components/ui/ProblemAlert';
import { DetailSkeleton } from '../components/ui/Skeleton';
import { useIntakeOperation } from '../intake/IntakeOperationContext';
import { cx } from '../lib/cx';
import { formatQuantity, formatText } from '../lib/format';
import { OFFER_SOURCE_LABEL } from '../lib/status';

/** Limite del documento accettato dal ponte, lo stesso del backend e del workflow: 1 MB. */
const MAX_DOCUMENT_BYTES = 1024 * 1024;

const FILE_INPUT_CLASSES =
  'w-full rounded-lg border border-border bg-surface px-3.5 py-3 text-base text-text file:mr-3 file:rounded-md file:border-0 file:bg-surface-muted file:px-3 file:py-1.5 file:text-sm file:font-medium file:text-text disabled:cursor-not-allowed disabled:opacity-60 sm:px-3 sm:py-2 sm:text-sm';

/**
 * «Intake da PDF»: la sezione locale per provare il flusso n8n dal browser.
 *
 * La sezione c'è sempre; quello che cambia è lo stato del ponte (`GET /api/v1/intake/bridge`):
 * - ponte spento (demo pubblica, CI, avvio locale senza n8n): l'area di caricamento resta visibile
 *   ma oscurata e disabilitata, con la spiegazione del perché e nessuna chiamata di upload;
 * - ponte acceso: `PROCUREMENT_MANAGER` e `BUYER` caricano un PDF (≤ 1 MB) e vedono l'esito — il
 *   link alla bozza `/offers/:offerId`, l'elenco completo dei problemi del `422` o l'errore
 *   leggibile; `VIEWER` e `ADMIN` restano in sola lettura.
 *
 * Nessuna chiave e nessun indirizzo di n8n passano dal browser: il file va al backend con il token
 * dell'utente in memoria e il backend lo inoltra al webhook.
 *
 * L'invio e il suo stato vivono nel contesto globale `IntakeOperationProvider` (sopra il router):
 * cambiando sezione l'operazione continua in background, la voce «Intake da PDF» in barra laterale
 * lo segnala e al ritorno la pagina ritrova attesa, esito o errore. «Annulla attesa» chiude solo la
 * richiesta dal browser: il workflow n8n può completare comunque, e l'idempotenza per impronta del
 * backend evita doppioni se lo stesso documento viene ricaricato.
 */
export function IntakePage() {
  const { canWrite } = usePermissions();
  const status = useQuery({
    queryKey: ['intake-bridge'],
    queryFn: getIntakeBridgeStatus,
    staleTime: 60_000,
  });
  const [file, setFile] = useState<File | null>(null);
  const [inputKey, setInputKey] = useState(0);
  const [formError, setFormError] = useState<string | null>(null);
  const {
    status: operationStatus,
    fileName,
    result,
    error,
    startUpload,
    cancelWait,
    acknowledge,
  } = useIntakeOperation();
  const processing = operationStatus === 'processing';

  const enabled = status.data?.enabled === true;
  const uploadAllowed = enabled && canWrite;

  // A invio riuscito il selettore torna vuoto: nuovo `key` del campo file anche se l'esito arriva
  // mentre l'utente è su un'altra sezione (al ritorno il campo riparte comunque pulito).
  useEffect(() => {
    if (operationStatus === 'success') {
      setFile(null);
      setInputKey((key) => key + 1);
    }
  }, [operationStatus]);

  // Entrando in `/intake` l'esito è sotto gli occhi: il pallino in barra laterale si spegne.
  useEffect(() => {
    if (operationStatus === 'success' || operationStatus === 'error') {
      acknowledge();
    }
  }, [operationStatus, acknowledge]);

  const onFileChange = (event: ChangeEvent<HTMLInputElement>) => {
    setFile(event.target.files?.[0] ?? null);
    setFormError(null);
  };

  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setFormError(null);
    if (!uploadAllowed || processing) {
      return;
    }
    if (!file) {
      setFormError('Scegli il documento PDF da inviare.');
      return;
    }
    if (!file.name.toLowerCase().endsWith('.pdf')) {
      setFormError('Il documento deve essere un PDF (.pdf).');
      return;
    }
    if (file.size > MAX_DOCUMENT_BYTES) {
      setFormError('Il documento supera il limite di 1 MB.');
      return;
    }
    void startUpload(file);
  };

  if (status.isLoading) {
    return <DetailSkeleton />;
  }

  return (
    <div className="space-y-6">
      <PageHeader
        title="Intake da PDF"
        description="Carica un documento PDF: il workflow n8n locale lo interpreta con il modello configurato e SupplierOps crea una bozza di offerta da verificare."
      />

      {status.isError && (
        <ProblemAlert
          error={status.error}
          title="Impossibile verificare il ponte di intake"
          onRetry={() => void status.refetch()}
        />
      )}

      {!enabled && !status.isError && (
        <Alert
          tone="info"
          icon={<IconInfo className="size-5" />}
          title="Solo in locale · Non attivo"
        >
          <p>
            L&apos;intake da PDF tramite n8n si prova in locale: n8n non è ospitato sulla demo
            pubblica per i limiti di memoria del piano gratuito. Su questo server il ponte non è
            configurato, quindi l&apos;area di caricamento è disattivata e nessun documento può
            essere inviato.
          </p>
        </Alert>
      )}

      {enabled && !canWrite && (
        <Alert tone="info" icon={<IconInfo className="size-5" />} title="Solo lettura">
          <p>
            Il tuo ruolo può consultare questa sezione ma non inviare documenti: l&apos;invio spetta
            a procurement manager e buyer.
          </p>
        </Alert>
      )}

      {processing ? (
        <Card className="flex flex-col items-center justify-center gap-4 px-6 py-12 text-center">
          <PdfScanLoader className="size-24" />
          <div className="space-y-2">
            <h2 className="text-lg font-semibold text-text">Elaborazione PDF in corso…</h2>
            <p className="mx-auto max-w-md text-sm text-text-muted">
              Può richiedere fino a 1 minuto. Puoi navigare nelle altre sezioni senza annullare
              l&apos;operazione.
            </p>
            {fileName !== null && (
              <p className="font-mono text-xs break-all text-text-muted">{fileName}</p>
            )}
          </div>
          <Button variant="secondary" onClick={cancelWait}>
            Annulla attesa
          </Button>
          <p className="mx-auto max-w-md text-xs text-text-muted">
            Annullare l&apos;attesa chiude solo questa richiesta dal browser: il workflow n8n può
            completare l&apos;elaborazione sul server.
          </p>
        </Card>
      ) : (
        <Card className="p-4 sm:p-5">
          <CardHeader
            title="Documento dell'offerta"
            description="Solo PDF fino a 1 MB con testo selezionabile. Il workflow interpreta il documento con il modello configurato in n8n: un'offerta con i dati leggibili crea una bozza; i campi incerti sono elencati nel rifiuto con il motivo dichiarato dal modello."
          />
          <form
            className={cx('mt-4 max-w-xl space-y-4', !uploadAllowed && 'opacity-60')}
            onSubmit={submit}
            noValidate
            aria-disabled={!uploadAllowed}
          >
            <Field
              htmlFor="intake-file"
              label="Documento dell'offerta (PDF)"
              hint="Il file va al backend di SupplierOps, che lo inoltra al workflow n8n: nessuna chiave nel browser."
              error={formError ?? undefined}
            >
              <input
                key={inputKey}
                id="intake-file"
                type="file"
                accept=".pdf,application/pdf"
                className={FILE_INPUT_CLASSES}
                disabled={!uploadAllowed || processing}
                aria-invalid={formError ? true : undefined}
                aria-describedby={formError ? 'intake-file-error' : undefined}
                onChange={onFileChange}
              />
            </Field>
            <Button
              type="submit"
              variant="primary"
              disabled={!uploadAllowed || processing || file === null}
            >
              <IconUpload className="size-4" />
              {processing ? 'Elaborazione in corso…' : 'Analizza PDF'}
            </Button>
          </form>
          <p className="mt-4 text-xs text-text-muted">
            La bozza nasce in stato <code className="font-mono">DRAFT</code> con provenienza{' '}
            <code className="font-mono">INTAKE</code>: la presenta il buyer, mai l&apos;automazione.
          </p>
        </Card>
      )}

      {operationStatus === 'success' && result !== null && (
        <Card className="p-4 sm:p-5">
          <Alert
            tone="success"
            icon={<IconInfo className="size-5" />}
            title="Bozza di offerta pronta"
          >
            <p>
              La stessa impronta non crea duplicati: se il documento era già stato caricato, questa
              è la bozza esistente.
            </p>
            <dl className="mt-3 grid gap-x-4 gap-y-2 text-sm sm:grid-cols-2">
              <div>
                <dt className="text-xs text-text-muted">Stato</dt>
                <dd className="font-medium">{formatText(result.status)}</dd>
              </div>
              <div>
                <dt className="text-xs text-text-muted">Provenienza</dt>
                <dd className="font-medium">
                  {OFFER_SOURCE_LABEL[result.source] ?? formatText(result.source)}
                </dd>
              </div>
              <div>
                <dt className="text-xs text-text-muted">Richiesta</dt>
                <dd className="font-medium">{formatText(result.rfqNumber)}</dd>
              </div>
              <div>
                <dt className="text-xs text-text-muted">Fornitore (P. IVA)</dt>
                <dd className="font-medium">{formatText(result.supplierVatNumber)}</dd>
              </div>
              <div>
                <dt className="text-xs text-text-muted">Righe</dt>
                <dd className="font-medium tabular-nums">{formatQuantity(result.lineCount)}</dd>
              </div>
            </dl>
            <p className="mt-3">
              <Link
                to={`/offers/${result.offerId}`}
                className="font-medium text-primary-ink underline-offset-2 hover:underline"
              >
                Apri la bozza
              </Link>
            </p>
          </Alert>
        </Card>
      )}

      {operationStatus === 'error' && error !== null && (
        <ProblemAlert error={error} title="Intake non riuscito" />
      )}
    </div>
  );
}
