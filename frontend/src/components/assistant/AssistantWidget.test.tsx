import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { readFileSync } from 'node:fs';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import { getAssistantStatus, sendAssistantMessage } from '../../api/endpoints';
import { apiError } from '../../test/helpers';
import { AssistantWidget } from './AssistantWidget';

const widgetCss = readFileSync('src/index.css', 'utf8');

vi.mock('../../api/endpoints', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../../api/endpoints')>();
  return { ...actual, getAssistantStatus: vi.fn(), sendAssistantMessage: vi.fn() };
});

const statusMock = vi.mocked(getAssistantStatus);
const sendMock = vi.mocked(sendAssistantMessage);

function renderWidget() {
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false, gcTime: 0 }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={['/orders']}>
        <Routes>
          <Route path="/orders" element={<AssistantWidget />} />
          <Route path="/orders/:orderId" element={<div>Dettaglio ordine</div>} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

async function openPanel() {
  const user = userEvent.setup();
  await user.click(screen.getByRole('button', { name: "Apri l'assistente in sola lettura" }));
  return { user, panel: screen.getByRole('dialog', { name: 'Assistente in sola lettura' }) };
}

describe('AssistantWidget', () => {
  beforeEach(() => {
    statusMock.mockResolvedValue({ enabled: true });
  });

  afterEach(() => {
    statusMock.mockReset();
    sendMock.mockReset();
  });

  it('il robottino è sempre presente, dice se la finestrella è aperta e la apre o la chiude', async () => {
    renderWidget();
    const bot = screen.getByRole('button', { name: "Apri l'assistente in sola lettura" });

    expect(bot).toHaveAttribute('aria-expanded', 'false');
    expect(bot).toHaveAttribute('aria-controls', 'assistant-panel');
    // Il disegno del robottino è un SVG inline: nessuna richiesta di rete, nessuna dipendenza.
    expect(bot.querySelector('svg')).not.toBeNull();

    await userEvent.setup().click(bot);
    expect(bot).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByRole('dialog', { name: 'Assistente in sola lettura' })).toBeInTheDocument();

    // Il robottino resta visibile anche con la finestrella aperta: un secondo clic la chiude.
    await userEvent.setup().click(bot);
    expect(bot).toHaveAttribute('aria-expanded', 'false');
    expect(screen.queryByRole('dialog', { name: 'Assistente in sola lettura' })).toBeNull();
  });

  it('lo stile del widget è nel foglio di stile, con «movimento ridotto» rispettato', () => {
    expect(widgetCss).toContain('.assistant-btn');
    expect(widgetCss).toContain('.assistant-pop');
    expect(widgetCss).toContain('assistant-pop-in');
    expect(widgetCss).toMatch(/@media \(prefers-reduced-motion: reduce\)[\s\S]*?\.assistant-eyes/);
  });

  it('si apre dal pulsante in basso e si chiude con Esc o con la X', async () => {
    renderWidget();
    const { panel } = await openPanel();

    expect(panel).toHaveTextContent('Sola lettura');
    expect(panel).toHaveTextContent('Ctrl/⌘K');

    fireEvent.keyDown(window, { key: 'Escape' });
    expect(screen.queryByRole('dialog', { name: 'Assistente in sola lettura' })).toBeNull();

    const { user } = await openPanel();
    await user.click(screen.getByRole('button', { name: "Chiudi l'assistente" }));
    expect(screen.queryByRole('dialog', { name: 'Assistente in sola lettura' })).toBeNull();
  });

  it('con enabled: false spiega che non è configurato e non invia domande', async () => {
    statusMock.mockResolvedValue({ enabled: false });
    renderWidget();
    await openPanel();

    expect(
      await screen.findByText(/Assistente non configurato su questo ambiente/),
    ).toBeInTheDocument();
    expect(screen.getByLabelText("Domanda per l'assistente")).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Invia la domanda' })).toBeDisabled();
    expect(
      screen.getByRole('button', { name: 'Che ordini sono in attesa di approvazione?' }),
    ).toBeDisabled();
    expect(sendMock).not.toHaveBeenCalled();
  });

  it('invia la domanda, mostra la risposta e apre il documento citato', async () => {
    sendMock.mockResolvedValue({
      answer: "C'è un ordine in attesa di approvazione.",
      citations: [
        { id: 'order-1', type: 'ORDER', label: 'PO-2026-000001', href: '/orders/order-1' },
      ],
      toolCallsUsed: 1,
    });
    renderWidget();
    const { user } = await openPanel();

    const input = screen.getByLabelText("Domanda per l'assistente");
    await waitFor(() => expect(input).toBeEnabled());
    await user.type(input, 'Che ordini ci sono?');
    await user.click(screen.getByRole('button', { name: 'Invia la domanda' }));

    expect(await screen.findByText("C'è un ordine in attesa di approvazione.")).toBeInTheDocument();
    expect(sendMock.mock.calls[0][0]).toEqual({
      message: 'Che ordini ci sono?',
      history: undefined,
    });

    const citation = screen.getByRole('link', { name: 'Ordine: PO-2026-000001' });
    expect(citation).toHaveAttribute('href', '/orders/order-1');

    await user.click(citation);
    expect(await screen.findByText('Dettaglio ordine')).toBeInTheDocument();
  });

  it('manda la cronologia dei turni precedenti al secondo invio', async () => {
    sendMock.mockResolvedValueOnce({ answer: 'Prima risposta.', citations: [], toolCallsUsed: 0 });
    sendMock.mockResolvedValueOnce({
      answer: 'Seconda risposta.',
      citations: [],
      toolCallsUsed: 0,
    });
    renderWidget();
    const { user } = await openPanel();

    const input = screen.getByLabelText("Domanda per l'assistente");
    await waitFor(() => expect(input).toBeEnabled());
    await user.type(input, 'Prima domanda');
    await user.click(screen.getByRole('button', { name: 'Invia la domanda' }));
    await screen.findByText('Prima risposta.');

    await user.type(input, 'Seconda domanda');
    await user.click(screen.getByRole('button', { name: 'Invia la domanda' }));
    await screen.findByText('Seconda risposta.');

    expect(sendMock.mock.calls[1][0]).toEqual({
      message: 'Seconda domanda',
      history: [
        { role: 'user', content: 'Prima domanda' },
        { role: 'assistant', content: 'Prima risposta.' },
      ],
    });
  });

  it('mostra il codice vero quando l’assistente non è disponibile', async () => {
    sendMock.mockRejectedValue(
      apiError(503, 'assistant_unavailable', 'Il servizio del modello non è raggiungibile'),
    );
    renderWidget();
    const { user } = await openPanel();

    const input = screen.getByLabelText("Domanda per l'assistente");
    await waitFor(() => expect(input).toBeEnabled());
    await user.type(input, 'Che ordini ci sono?');
    await user.click(screen.getByRole('button', { name: 'Invia la domanda' }));

    expect(await screen.findByText(/servizio del modello non è raggiungibile/)).toBeInTheDocument();
    expect(screen.getByText('assistant_unavailable')).toBeInTheDocument();
    // La domanda resta visibile nel dialogo, così si capisce cosa non ha risposto.
    expect(screen.getByText('Che ordini ci sono?')).toBeInTheDocument();
  });
});
