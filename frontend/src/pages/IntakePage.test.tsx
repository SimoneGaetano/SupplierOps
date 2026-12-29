import { readFileSync } from 'node:fs';

import { act, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { Link, useNavigate } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getIntakeBridgeStatus, uploadIntakeDocument } from '../api/endpoints';
import type { IntakeBridgeOfferResponse } from '../api/types';
import { apiError, renderScreen } from '../test/helpers';
import { IntakePage } from './IntakePage';

vi.mock('../api/endpoints', () => ({
  getIntakeBridgeStatus: vi.fn(),
  uploadIntakeDocument: vi.fn(),
}));

const statusMock = vi.mocked(getIntakeBridgeStatus);
const uploadMock = vi.mocked(uploadIntakeDocument);
const indexCss = readFileSync('src/index.css', 'utf8');

function renderIntake(roles: string[] = ['BUYER']) {
  return renderScreen(<IntakePage />, { route: '/intake', path: '/intake', roles });
}

function pdfFile(name = '01-offerta-tabella-semplice.pdf') {
  return new File(['%PDF-1.4\n% prova\n'], name, { type: 'application/pdf' });
}

function deferred<T>() {
  let resolve!: (value: T) => void;
  let reject!: (reason?: unknown) => void;
  const promise = new Promise<T>((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

function draft(offerId = 'offer-9'): IntakeBridgeOfferResponse {
  return {
    offerId,
    status: 'DRAFT',
    source: 'INTAKE',
    rfqNumber: 'RFQ-2026-000002',
    supplierVatNumber: 'IT11111111111',
    lineCount: 4,
  };
}

function LeaveIntakeButton() {
  const navigate = useNavigate();
  return (
    <button type="button" onClick={() => navigate('/suppliers')}>
      Vai ai fornitori
    </button>
  );
}

function renderIntakeWithNavigation() {
  return renderScreen(
    <>
      <LeaveIntakeButton />
      <IntakePage />
    </>,
    {
      route: '/intake',
      path: '/intake',
      roles: ['BUYER'],
      extraRoutes: [
        { path: '/suppliers', element: <Link to="/intake">Torna all&apos;intake</Link> },
      ],
    },
  );
}

describe('IntakePage', () => {
  beforeEach(() => {
    statusMock.mockReset();
    uploadMock.mockReset();
  });

  it('con il ponte spento la sezione c’è ma è oscurata e disabilitata: nessun upload parte', async () => {
    statusMock.mockResolvedValue({ enabled: false });
    renderIntake();

    expect(await screen.findByText('Solo in locale · Non attivo')).toBeInTheDocument();
    expect(screen.getByText(/n8n non è ospitato sulla demo pubblica/)).toBeInTheDocument();
    const input = screen.getByLabelText("Documento dell'offerta (PDF)");
    expect(input).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Analizza PDF' })).toBeDisabled();
    const form = input.closest('form');
    expect(form).toHaveAttribute('aria-disabled', 'true');
    expect(form?.className).toContain('opacity-60');
    expect(uploadMock).not.toHaveBeenCalled();
  });

  it('con il ponte acceso un BUYER carica un PDF e vede la bozza con il link', async () => {
    const user = userEvent.setup();
    statusMock.mockResolvedValue({ enabled: true });
    uploadMock.mockResolvedValue({
      offerId: 'offer-9',
      status: 'DRAFT',
      source: 'INTAKE',
      rfqNumber: 'RFQ-2026-000002',
      supplierVatNumber: 'IT11111111111',
      lineCount: 4,
    });
    renderIntake(['BUYER']);

    const input = (await screen.findByLabelText(
      "Documento dell'offerta (PDF)",
    )) as HTMLInputElement;
    expect(input).toBeEnabled();
    expect(screen.queryByText('Solo in locale · Non attivo')).not.toBeInTheDocument();
    const submit = screen.getByRole('button', { name: 'Analizza PDF' });
    expect(submit).toBeDisabled();
    await user.upload(input, pdfFile());
    expect(submit).toBeEnabled();
    await user.click(submit);

    await waitFor(() => expect(uploadMock).toHaveBeenCalledTimes(1));
    expect(uploadMock.mock.calls[0][0]).toBeInstanceOf(File);
    expect((uploadMock.mock.calls[0][0] as File).name).toBe('01-offerta-tabella-semplice.pdf');
    expect(await screen.findByText('Bozza di offerta pronta')).toBeInTheDocument();
    expect(screen.getByText('Da documento')).toBeInTheDocument();
    expect(screen.getByText('RFQ-2026-000002')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Apri la bozza' })).toHaveAttribute(
      'href',
      '/offers/offer-9',
    );
  });

  it('con il ponte acceso un VIEWER resta in sola lettura', async () => {
    statusMock.mockResolvedValue({ enabled: true });
    renderIntake(['VIEWER']);

    expect(await screen.findByText('Solo lettura')).toBeInTheDocument();
    expect(screen.getByLabelText("Documento dell'offerta (PDF)")).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Analizza PDF' })).toBeDisabled();
    expect(uploadMock).not.toHaveBeenCalled();
  });

  it('il 422 del workflow mostra l’elenco completo dei problemi', async () => {
    const user = userEvent.setup();
    statusMock.mockResolvedValue({ enabled: true });
    uploadMock.mockRejectedValue(
      apiError(422, 'intake_validation_failed', 'Dati di intake non validi: 2 problemi rilevati', [
        { field: 'validUntil', message: 'La validità è obbligatoria' },
        { field: 'lines[2].sku', message: 'SKU inesistente' },
      ]),
    );
    renderIntake(['PROCUREMENT_MANAGER']);

    await user.upload(await screen.findByLabelText("Documento dell'offerta (PDF)"), pdfFile());
    await user.click(screen.getByRole('button', { name: 'Analizza PDF' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Intake non riuscito');
    expect(alert).toHaveTextContent('intake_validation_failed');
    expect(alert).toHaveTextContent('validUntil: La validità è obbligatoria');
    expect(alert).toHaveTextContent('lines[2].sku: SKU inesistente');
  });

  it('durante l’elaborazione mostra la vista di attesa al posto del form, con annulla onesto', async () => {
    const user = userEvent.setup();
    statusMock.mockResolvedValue({ enabled: true });
    const pending = deferred<IntakeBridgeOfferResponse>();
    uploadMock.mockReturnValue(pending.promise);
    renderIntake();

    await user.upload(await screen.findByLabelText("Documento dell'offerta (PDF)"), pdfFile());
    await user.click(screen.getByRole('button', { name: 'Analizza PDF' }));

    expect(await screen.findByText('Elaborazione PDF in corso…')).toBeInTheDocument();
    expect(
      screen.getByText(/Può richiedere fino a 1 minuto\. Puoi navigare nelle altre sezioni/),
    ).toBeInTheDocument();
    expect(screen.getByText('01-offerta-tabella-semplice.pdf')).toBeInTheDocument();
    expect(screen.queryByLabelText("Documento dell'offerta (PDF)")).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Annulla attesa' }));

    const signal = uploadMock.mock.calls[0][1] as AbortSignal | undefined;
    expect(signal?.aborted).toBe(true);
    expect(screen.queryByText('Elaborazione PDF in corso…')).not.toBeInTheDocument();
    expect(await screen.findByLabelText("Documento dell'offerta (PDF)")).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Analizza PDF' })).toBeEnabled();

    // Una risposta tardiva del mock non riporta la pagina a un esito che non le appartiene.
    await act(async () => {
      pending.resolve(draft('tardi'));
    });
    expect(screen.queryByText('Bozza di offerta pronta')).not.toBeInTheDocument();
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('cambiando sezione l’elaborazione continua e al ritorno si ritrova attesa o esito', async () => {
    const user = userEvent.setup();
    statusMock.mockResolvedValue({ enabled: true });
    const pending = deferred<IntakeBridgeOfferResponse>();
    uploadMock.mockReturnValue(pending.promise);
    renderIntakeWithNavigation();

    await user.upload(await screen.findByLabelText("Documento dell'offerta (PDF)"), pdfFile());
    await user.click(screen.getByRole('button', { name: 'Analizza PDF' }));
    expect(await screen.findByText('Elaborazione PDF in corso…')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Vai ai fornitori' }));
    expect(screen.getByRole('link', { name: "Torna all'intake" })).toBeInTheDocument();
    expect(screen.queryByText('Elaborazione PDF in corso…')).not.toBeInTheDocument();

    // Tornando mentre è ancora in corso si ritrova la vista di attesa, non il form.
    await user.click(screen.getByRole('link', { name: "Torna all'intake" }));
    expect(await screen.findByText('Elaborazione PDF in corso…')).toBeInTheDocument();
    expect(screen.queryByLabelText("Documento dell'offerta (PDF)")).not.toBeInTheDocument();

    // Si esce di nuovo e l'operazione finisce mentre l'utente è altrove.
    await user.click(screen.getByRole('button', { name: 'Vai ai fornitori' }));
    await act(async () => {
      pending.resolve(draft());
    });
    await user.click(screen.getByRole('link', { name: "Torna all'intake" }));

    expect(await screen.findByText('Bozza di offerta pronta')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Apri la bozza' })).toHaveAttribute(
      'href',
      '/offers/offer-9',
    );
  });

  it('controlla estensione e dimensione prima di chiamare il backend', async () => {
    // `applyAccept: false` bypassa il filtro `accept` del browser: il test vuole proprio il
    // controllo dell'estensione fatto dal modulo quando un file non PDF arriva comunque.
    const user = userEvent.setup({ applyAccept: false });
    statusMock.mockResolvedValue({ enabled: true });
    renderIntake(['BUYER']);
    const input = (await screen.findByLabelText(
      "Documento dell'offerta (PDF)",
    )) as HTMLInputElement;

    await user.upload(input, new File(['ciao'], 'note.txt', { type: 'text/plain' }));
    await user.click(screen.getByRole('button', { name: 'Analizza PDF' }));
    expect(await screen.findByText('Il documento deve essere un PDF (.pdf).')).toBeInTheDocument();
    expect(uploadMock).not.toHaveBeenCalled();

    await user.upload(
      input,
      new File([new Uint8Array(1024 * 1024 + 1)], 'grande.pdf', { type: 'application/pdf' }),
    );
    await user.click(screen.getByRole('button', { name: 'Analizza PDF' }));
    expect(await screen.findByText('Il documento supera il limite di 1 MB.')).toBeInTheDocument();
    expect(uploadMock).not.toHaveBeenCalled();
  });

  it('un ponte spento lato server durante l’invio mostra intake_bridge_not_configured', async () => {
    const user = userEvent.setup();
    statusMock.mockResolvedValue({ enabled: true });
    uploadMock.mockRejectedValue(
      apiError(
        503,
        'intake_bridge_not_configured',
        'Ponte di intake non configurato: il webhook n8n non è impostato su questo server',
      ),
    );
    renderIntake(['BUYER']);

    await user.upload(await screen.findByLabelText("Documento dell'offerta (PDF)"), pdfFile());
    await user.click(screen.getByRole('button', { name: 'Analizza PDF' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('intake_bridge_not_configured');
    expect(alert).toHaveTextContent('Ponte di intake non configurato');
  });

  it('le animazioni di attesa e della voce in sidebar sono spente con prefers-reduced-motion', () => {
    expect(indexCss).toContain('@keyframes intake-glow');
    expect(indexCss).toContain('.pdf-scan-line');
    expect(indexCss).toMatch(
      /@media \(prefers-reduced-motion: reduce\)\s*\{\s*\.intake-running\s*\{\s*animation: none;/,
    );
    expect(indexCss).toMatch(
      /@media \(prefers-reduced-motion: reduce\)[\s\S]*?\.pdf-scan-line\s*\{\s*animation: none;/,
    );
  });

  it('se lo stato del ponte non si legge lo dice e lascia il caricamento disabilitato', async () => {
    statusMock.mockRejectedValue(apiError(500, 'internal_error', 'Errore interno'));
    renderIntake();

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Impossibile verificare il ponte di intake');
    expect(screen.getByLabelText("Documento dell'offerta (PDF)")).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Analizza PDF' })).toBeDisabled();
  });
});
