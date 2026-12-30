import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useEffect } from 'react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import {
  getAssistantStatus,
  sendAssistantMessage,
  uploadIntakeDocument,
} from '../../api/endpoints';
import { AuthContext, type AuthContextValue } from '../../auth/AuthContext';
import { useIntakeOperation } from '../../intake/IntakeOperationContext';
import { IntakeOperationProvider } from '../../intake/IntakeOperationProvider';
import { ThemeProvider } from '../../theme/ThemeProvider';
import { AppShell } from './AppShell';

vi.mock('../../api/endpoints', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../../api/endpoints')>();
  return {
    ...actual,
    uploadIntakeDocument: vi.fn(),
    getAssistantStatus: vi.fn(),
    sendAssistantMessage: vi.fn(),
  };
});

const uploadMock = vi.mocked(uploadIntakeDocument);
const assistantStatusMock = vi.mocked(getAssistantStatus);
const assistantSendMock = vi.mocked(sendAssistantMessage);

function IntakeDriver() {
  const { startUpload } = useIntakeOperation();
  return (
    <button
      type="button"
      onClick={() =>
        void startUpload(new File(['%PDF-1.4'], 'offerta.pdf', { type: 'application/pdf' }))
      }
    >
      Avvia intake
    </button>
  );
}

function IntakeSectionProbe() {
  const { acknowledge } = useIntakeOperation();
  useEffect(() => {
    acknowledge();
  }, [acknowledge]);
  return <div>Sezione intake</div>;
}

function authValue(overrides: Partial<AuthContextValue> = {}): AuthContextValue {
  return {
    status: 'authenticated',
    user: {
      id: 'u1',
      email: 'buyer@demo.supplierops.example',
      fullName: 'Mario Rossi',
      active: true,
      roles: ['BUYER'],
      createdAt: '2026-01-01T00:00:00Z',
    },
    login: vi.fn(),
    logout: vi.fn().mockResolvedValue(undefined),
    updateCurrentUser: vi.fn(),
    ...overrides,
  };
}

function renderShell(
  auth: AuthContextValue = authValue(),
  initialPath = '/suppliers',
  withIntakeDriver = false,
) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: 0 } } });
  return render(
    <ThemeProvider>
      <QueryClientProvider client={client}>
        <AuthContext.Provider value={auth}>
          <IntakeOperationProvider>
            {withIntakeDriver && <IntakeDriver />}
            <MemoryRouter initialEntries={[initialPath]}>
              <Routes>
                <Route element={<AppShell />}>
                  <Route path="/suppliers" element={<div>Elenco fornitori</div>} />
                  <Route path="/rfqs" element={<div>Elenco richieste</div>} />
                  <Route path="/orders" element={<div>Elenco ordini</div>} />
                  <Route path="/intake" element={<IntakeSectionProbe />} />
                  <Route path="/" element={<div>Contenuto panoramica</div>} />
                </Route>
                <Route path="/login" element={<div>Schermata di accesso</div>} />
              </Routes>
            </MemoryRouter>
          </IntakeOperationProvider>
        </AuthContext.Provider>
      </QueryClientProvider>
    </ThemeProvider>,
  );
}

describe('AppShell', () => {
  beforeEach(() => {
    // L'assistente è configurato: il pannello si apre e il campo della domanda è attivo.
    assistantStatusMock.mockResolvedValue({ enabled: true });
  });

  afterEach(() => {
    uploadMock.mockReset();
    assistantStatusMock.mockReset();
    assistantSendMock.mockReset();
    window.localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  it('la barra laterale ha i due gruppi, solo le voci esistenti, e segnala quella attiva', () => {
    renderShell();

    const nav = screen.getByRole('navigation', { name: 'Navigazione principale' });
    const links = Array.from(nav.querySelectorAll('a')).map((link) => link.textContent);
    expect(links).toEqual([
      'Panoramica',
      'Fornitori',
      'Prodotti',
      'KPI fornitori',
      'Richieste di offerta',
      'Ordini',
      'Incidenti',
      'Intake da PDF',
    ]);
    expect(within(nav).getByText('Generale')).toBeInTheDocument();
    expect(within(nav).getByText('Approvvigionamento')).toBeInTheDocument();

    expect(screen.getByRole('link', { name: 'Fornitori' })).toHaveAttribute('aria-current', 'page');
    expect(screen.getByRole('link', { name: 'Panoramica' })).not.toHaveAttribute('aria-current');
    expect(screen.getByRole('main')).toHaveTextContent('Elenco fornitori');

    // Nessuna voce verso pagine che non esistono: offerte e consegne si aprono dai documenti,
    // gli utenti sono solo per gli amministratori.
    for (const missing of ['Offerte', 'Consegne', 'Utenti', 'Amministrazione']) {
      expect(screen.queryByRole('link', { name: missing })).not.toBeInTheDocument();
      expect(screen.queryByText(missing)).not.toBeInTheDocument();
    }
  });

  it('il gruppo Amministrazione con Utenti compare solo agli amministratori', () => {
    const buyerView = renderShell();
    expect(screen.queryByRole('link', { name: 'Utenti' })).not.toBeInTheDocument();
    buyerView.unmount();

    const adminAuth = authValue({
      user: {
        id: 'u1',
        email: 'admin@demo.supplierops.example',
        fullName: 'Amministratore',
        active: true,
        roles: ['ADMIN'],
        createdAt: '2026-01-01T00:00:00Z',
      },
    });
    renderShell(adminAuth);

    const nav = screen.getByRole('navigation', { name: 'Navigazione principale' });
    expect(within(nav).getByText('Amministrazione')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Utenti' })).toHaveAttribute('href', '/users');
  });

  it('la riga utente apre «Account e impostazioni» e non c’è più il collegamento «Cambia password»', () => {
    renderShell();
    const sidebar = screen.getByRole('complementary');
    const account = within(sidebar).getByRole('link', {
      name: 'Account e impostazioni — Mario Rossi',
    });
    expect(account).toHaveAttribute('href', '/settings');
    expect(account).toHaveAttribute('title', 'Account e impostazioni');
    expect(screen.queryByRole('link', { name: 'Cambia password' })).not.toBeInTheDocument();
  });

  it('richieste di offerta e ordini sono nel gruppo Approvvigionamento, con la voce attiva', () => {
    renderShell(authValue(), '/rfqs');

    expect(screen.getByRole('link', { name: 'Richieste di offerta' })).toHaveAttribute(
      'aria-current',
      'page',
    );
    expect(screen.getByRole('link', { name: 'Ordini' })).toHaveAttribute('href', '/orders');
    expect(screen.getByRole('main')).toHaveTextContent('Elenco richieste');
  });

  it('mostra il logo a colori in alto a sinistra in ogni schermata (sidebar e, sotto lg, barra in alto)', () => {
    renderShell();

    // Due punti di ingresso al marchio: in cima alla barra laterale e nella barra in alto, che lo
    // mostra quando la barra laterale diventa un pannello a scomparsa.
    expect(screen.getAllByRole('img', { name: 'SupplierOps' })).toHaveLength(2);
    const brandLinks = screen.getAllByRole('link', { name: 'SupplierOps — Panoramica' });
    expect(brandLinks).toHaveLength(2);
    for (const link of brandLinks) {
      expect(link).toHaveAttribute('href', '/');
    }
  });

  it('in fondo alla barra laterale utente, ruoli ed esci (che riporta al login)', async () => {
    const user = userEvent.setup();
    const auth = authValue();
    renderShell(auth);

    const sidebar = screen.getByRole('complementary');
    expect(within(sidebar).getByText('Mario Rossi')).toBeInTheDocument();
    expect(within(sidebar).getByText('BUYER')).toBeInTheDocument();
    // Il tasto del tema non sta nella barra laterale: è nella barra in alto.
    expect(within(sidebar).queryByRole('button', { name: /^Tema: / })).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Esci' }));

    expect(auth.logout).toHaveBeenCalledTimes(1);
    expect(await screen.findByText('Schermata di accesso')).toBeInTheDocument();
  });

  it('il tema è un tasto unico nella barra in alto, con la sola icona dello stato attivo', () => {
    renderShell();

    const header = screen.getByRole('banner');
    const themeButtons = within(header)
      .getAllByRole('button')
      .filter((candidate) => /^Tema: /.test(candidate.getAttribute('aria-label') ?? ''));

    // Un solo tasto, non tre in fila.
    expect(themeButtons).toHaveLength(1);
    const [button] = themeButtons;
    expect(button).toHaveAccessibleName('Tema: Sistema');
    expect(button).toHaveAttribute('title', 'Tema: Sistema — clic per chiaro');
    // Solo l'icona: nessuna parola accanto.
    expect(button).toHaveTextContent('');
    expect(button.querySelector('svg')).not.toBeNull();
  });

  it('il menu a scomparsa si apre dal pulsante in alto e si chiude con la X', async () => {
    const user = userEvent.setup();
    renderShell();

    await user.click(screen.getByRole('button', { name: 'Apri il menu' }));
    const close = screen.getByRole('button', { name: 'Chiudi il menu' });

    await user.click(close);
    expect(screen.queryByRole('button', { name: 'Chiudi il menu' })).not.toBeInTheDocument();
  });

  it('Ctrl+K apre la ricerca globale e Esc la chiude', () => {
    renderShell();

    fireEvent.keyDown(window, { key: 'k', ctrlKey: true });
    expect(screen.getByRole('dialog', { name: 'Ricerca globale' })).toBeInTheDocument();
    expect(screen.getByRole('searchbox', { name: 'Ricerca globale' })).toBeInTheDocument();

    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.queryByRole('dialog', { name: 'Ricerca globale' })).not.toBeInTheDocument();
  });

  it('la voce Intake da PDF in barra laterale segnala elaborazione, riuscita e fallita', async () => {
    const user = userEvent.setup();
    let finish: () => void = () => {};
    uploadMock.mockImplementation(
      () =>
        new Promise((resolve) => {
          finish = () =>
            resolve({
              offerId: 'offer-1',
              status: 'DRAFT',
              source: 'INTAKE',
              rfqNumber: 'RFQ-2026-000002',
              supplierVatNumber: 'IT11111111111',
              lineCount: 4,
            });
        }),
    );
    renderShell(authValue(), '/suppliers', true);
    expect(screen.getByRole('link', { name: 'Intake da PDF' })).not.toHaveClass('intake-running');

    await user.click(screen.getByRole('button', { name: 'Avvia intake' }));

    await waitFor(() =>
      expect(screen.getByRole('link', { name: /Intake da PDF/ })).toHaveClass('intake-running'),
    );
    expect(screen.getByRole('link', { name: /Intake da PDF/ })).toHaveAttribute(
      'aria-busy',
      'true',
    );
    expect(screen.getByText(', elaborazione in corso')).toBeInTheDocument();

    await act(async () => {
      finish();
    });

    await waitFor(() =>
      expect(screen.getByRole('link', { name: /Intake da PDF/ })).toHaveClass('intake-done'),
    );
    expect(screen.getByRole('link', { name: /Intake da PDF/ })).not.toHaveAttribute('aria-busy');
    expect(screen.getByText(', ultimo invio riuscito')).toBeInTheDocument();

    // Entrando nella sezione intake il pallino dell'esito si spegne (l'esito resta in pagina).
    await user.click(screen.getByRole('link', { name: /Intake da PDF/ }));
    expect(screen.getByText('Sezione intake')).toBeInTheDocument();
    await waitFor(() =>
      expect(screen.getByRole('link', { name: 'Intake da PDF' })).not.toHaveClass('intake-done'),
    );
    expect(screen.queryByText(', ultimo invio riuscito')).not.toBeInTheDocument();
    await user.click(screen.getByRole('link', { name: 'Fornitori' }));

    uploadMock.mockRejectedValueOnce(new Error('servizio non disponibile'));
    await user.click(screen.getByRole('button', { name: 'Avvia intake' }));
    await waitFor(() =>
      expect(screen.getByRole('link', { name: /Intake da PDF/ })).toHaveClass('intake-error'),
    );
    expect(screen.getByText(', ultimo invio non riuscito')).toBeInTheDocument();
  });

  it('la barra laterale si comprime e ricorda la scelta', async () => {
    const user = userEvent.setup();
    renderShell();

    await user.click(screen.getByRole('button', { name: 'Comprimi la barra laterale' }));

    expect(window.localStorage.getItem('so-sidebar')).toBe('collapsed');
    expect(screen.getByRole('button', { name: 'Espandi la barra laterale' })).toBeInTheDocument();
    // A barra compressa restano le icone con il nome nel `title` (e per i lettori di schermo).
    expect(screen.getByRole('link', { name: 'Richieste di offerta' })).toHaveAttribute(
      'title',
      'Richieste di offerta',
    );
    expect(screen.getByRole('link', { name: 'Ordini' })).toHaveAttribute('title', 'Ordini');
  });

  it("il pannello dell'assistente c'è nelle schermate autenticate e non nel login", () => {
    const view = renderShell();
    expect(
      screen.getByRole('button', { name: "Apri l'assistente in sola lettura" }),
    ).toBeInTheDocument();
    view.unmount();

    renderShell(authValue(), '/login');
    expect(screen.queryByRole('button', { name: "Apri l'assistente in sola lettura" })).toBeNull();
  });

  it("la conversazione dell'assistente resta cambiando pagina", async () => {
    const user = userEvent.setup();
    assistantSendMock.mockResolvedValue({
      answer: 'Un ordine in bozza.',
      citations: [],
      toolCallsUsed: 1,
    });
    renderShell();

    await user.click(screen.getByRole('button', { name: "Apri l'assistente in sola lettura" }));
    const input = screen.getByLabelText("Domanda per l'assistente");
    await waitFor(() => expect(input).toBeEnabled());
    await user.type(input, 'Che ordini ci sono?');
    await user.click(screen.getByRole('button', { name: 'Invia la domanda' }));
    expect(await screen.findByText('Un ordine in bozza.')).toBeInTheDocument();

    // Cambio pagina: la shell resta montata, quindi il dialogo e i messaggi sono ancora lì.
    await user.click(screen.getByRole('link', { name: 'Richieste di offerta' }));
    expect(screen.getByRole('main')).toHaveTextContent('Elenco richieste');
    expect(screen.getByRole('dialog', { name: 'Assistente in sola lettura' })).toBeInTheDocument();
    expect(screen.getByText('Un ordine in bozza.')).toBeInTheDocument();
  });
});
