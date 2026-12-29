import { fireEvent, screen, within } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  getIntakeBridgeStatus,
  listIncidents,
  listOrders,
  listProducts,
  listRfqs,
  listSuppliers,
} from '../api/endpoints';
import type {
  IncidentSummaryResponse,
  OrderSummaryResponse,
  PageResponse,
  RfqResponse,
} from '../api/types';
import { apiError, renderScreen } from '../test/helpers';
import { HomePage } from './HomePage';

vi.mock('../api/endpoints', () => ({
  getIntakeBridgeStatus: vi.fn(),
  listIncidents: vi.fn(),
  listOrders: vi.fn(),
  listProducts: vi.fn(),
  listRfqs: vi.fn(),
  listSuppliers: vi.fn(),
}));

const statusMock = vi.mocked(getIntakeBridgeStatus);
const listRfqsMock = vi.mocked(listRfqs);
const listOrdersMock = vi.mocked(listOrders);
const listIncidentsMock = vi.mocked(listIncidents);
const listSuppliersMock = vi.mocked(listSuppliers);
const listProductsMock = vi.mocked(listProducts);

function page<T>(content: T[], totalElements = content.length): PageResponse<T> {
  return {
    content,
    page: 0,
    size: Math.max(1, content.length),
    totalElements,
    totalPages: totalElements === 0 ? 0 : 1,
  };
}

const sentRfq: RfqResponse = {
  id: 'rfq2',
  number: 'RFQ-2026-000002',
  title: '[DEMO] Intake da documento - richiesta dedicata',
  status: 'SENT',
  dueDate: '2030-12-31',
  sentAt: '2026-12-20T10:00:00Z',
  closedAt: null,
  cancelledAt: null,
  createdAt: '2026-12-20T09:00:00Z',
  updatedAt: '2026-12-20T10:00:00Z',
};

const approvedOrder: OrderSummaryResponse = {
  id: 'o1',
  number: 'PO-2026-000001',
  supplierId: 's1',
  supplierName: 'Officina Meccanica Alfa S.r.l.',
  status: 'APPROVED',
  fulfillmentStatus: 'PARTIALLY_RECEIVED',
  currency: 'EUR',
  totalAmount: 1250,
  createdAt: '2026-12-21T10:00:00Z',
};

const openIncident: IncidentSummaryResponse = {
  id: 'i1',
  orderId: 'o1',
  orderNumber: 'PO-2026-000001',
  type: 'SHORT_QUANTITY',
  status: 'OPEN',
  description: 'Mancano 5 pezzi',
  openedAt: '2026-12-22T10:00:00Z',
  resolvedAt: null,
};

function mockDefaults() {
  statusMock.mockResolvedValue({ enabled: false });
  listRfqsMock.mockResolvedValue(page([sentRfq]));
  listOrdersMock.mockImplementation((params) =>
    Promise.resolve(
      params.status === 'PENDING_APPROVAL'
        ? page<OrderSummaryResponse>([], 0)
        : page<OrderSummaryResponse>([approvedOrder], 1),
    ),
  );
  listIncidentsMock.mockResolvedValue(page([openIncident]));
  listSuppliersMock.mockResolvedValue(page([], 1));
  listProductsMock.mockResolvedValue(page([], 4));
}

function renderHome(roles: string[] = ['BUYER']) {
  return renderScreen(<HomePage />, { route: '/', path: '/', roles });
}

describe('HomePage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    statusMock.mockReset();
    listRfqsMock.mockReset();
    listOrdersMock.mockReset();
    listIncidentsMock.mockReset();
    listSuppliersMock.mockReset();
    listProductsMock.mockReset();
    mockDefaults();
  });

  it('mostra DTO reali, contatori con lineetta neutra a zero e card Intake spenta non cliccabile', async () => {
    renderHome(['BUYER']);

    expect(
      await screen.findByRole('heading', { name: 'Ciao, Mario Rossi', level: 1 }),
    ).toBeInTheDocument();
    expect(screen.getByText('Ecco cosa richiede attenzione.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '+ Nuova richiesta di offerta' })).toHaveAttribute(
      'href',
      '/rfqs/new',
    );
    expect(screen.queryByRole('link', { name: 'Gestione utenti' })).not.toBeInTheDocument();

    // Quattro contatori in alto: lineetta colorata solo dove il conteggio è maggiore di zero.
    const richieste = await screen.findByRole('link', { name: /Richieste inviate/ });
    expect(richieste).toHaveAttribute('href', '/rfqs');
    expect(richieste).toHaveTextContent('1');
    expect(richieste.querySelector('[aria-hidden="true"]')).toHaveClass('h-1', 'bg-info');

    const daApprovare = screen.getByRole('link', { name: /Ordini da approvare/ });
    expect(daApprovare).toHaveTextContent('0');
    expect(daApprovare.querySelector('[aria-hidden="true"]')).toHaveClass('bg-border');
    expect(daApprovare.querySelector('[aria-hidden="true"]')).not.toHaveClass('bg-warning');

    const approvati = screen.getByRole('link', { name: /Ordini approvati/ });
    expect(approvati).toHaveTextContent('1');
    expect(approvati.querySelector('[aria-hidden="true"]')).toHaveClass('bg-success');

    const incidentCounter = screen.getByRole('link', { name: /Incidenti aperti/ });
    expect(incidentCounter).toHaveTextContent('1');
    expect(incidentCounter.querySelector('[aria-hidden="true"]')).toHaveClass('bg-primary');

    // Ordini da gestire: numero, fornitore, stati reali e importo formattato.
    const ordersPanel = screen.getByRole('region', { name: 'Ordini da gestire' });
    const orderLink = await within(ordersPanel).findByRole('link', { name: /PO-2026-000001/ });
    expect(orderLink).toHaveAttribute('href', '/orders/o1');
    expect(orderLink).toHaveTextContent('Officina Meccanica Alfa S.r.l.');
    expect(orderLink).toHaveTextContent('Approvato');
    expect(orderLink).toHaveTextContent('Parzialmente ricevuto');
    expect(orderLink).toHaveTextContent(/1250,00/);

    // Incidenti: niente supplierName nel DTO, si mostrano ordine e descrizione.
    const incidentsPanel = screen.getByRole('region', {
      name: 'Incidenti aperti e prossime richieste',
    });
    const incidentLink = await within(incidentsPanel).findByRole('link', {
      name: /Quantità mancante/,
    });
    expect(incidentLink).toHaveAttribute('href', '/incidents/i1');
    expect(incidentLink).toHaveTextContent('Ordine PO-2026-000001');
    expect(incidentLink).toHaveTextContent('Mancano 5 pezzi');
    expect(incidentLink).toHaveTextContent('Aperto');
    expect(incidentLink).not.toHaveTextContent('Officina Meccanica Alfa S.r.l.');

    const rfqLink = await within(incidentsPanel).findByRole('link', {
      name: /RFQ-2026-000002/,
    });
    expect(rfqLink).toHaveAttribute('href', '/rfqs/rfq2');
    expect(rfqLink).toHaveTextContent('[DEMO] Intake da documento - richiesta dedicata');
    expect(rfqLink).toHaveTextContent('Scade il 31/12/2030');

    // Mini-card in fondo con i conteggi reali.
    const fornitori = await screen.findByRole('link', { name: /Fornitori attivi/ });
    expect(fornitori).toHaveTextContent('1');
    expect(fornitori).toHaveAttribute('href', '/suppliers');
    const prodotti = screen.getByRole('link', { name: /Prodotti attivi/ });
    expect(prodotti).toHaveTextContent('4');
    expect(prodotti).toHaveAttribute('href', '/products');
    const kpi = screen.getByRole('link', { name: /KPI fornitori/ });
    expect(kpi).toHaveAttribute('href', '/reports');
    expect(kpi).toHaveTextContent('Apri ›');

    // Intake spento: resta visibile, oscurata e non cliccabile.
    expect(await screen.findByText('Solo in locale · Non attivo')).toBeInTheDocument();
    const intakeCard = screen
      .getByText('Intake da PDF')
      .closest('[aria-disabled="true"]') as HTMLElement;
    expect(intakeCard).toHaveClass('border-dashed', 'opacity-60');
    expect(screen.queryByRole('link', { name: /Intake da PDF/ })).not.toBeInTheDocument();

    expect(listOrdersMock).toHaveBeenCalledWith(
      expect.objectContaining({ status: 'PENDING_APPROVAL' }),
    );
    expect(listOrdersMock).toHaveBeenCalledWith(expect.objectContaining({ status: 'APPROVED' }));
  });

  it('con il ponte attivo la card Intake diventa un link con «Apri ›»', async () => {
    statusMock.mockResolvedValue({ enabled: true });
    renderHome(['BUYER']);

    const link = await screen.findByRole('link', { name: /Intake da PDF/ });
    expect(link).toHaveAttribute('href', '/intake');
    expect(link).toHaveTextContent('Apri ›');
    expect(screen.queryByText('Solo in locale · Non attivo')).not.toBeInTheDocument();
  });

  it('mostra i pulsanti di testata in base ai ruoli: ADMIN gestione utenti, VIEWER nessuno', async () => {
    const { unmount } = renderHome(['ADMIN']);
    expect(await screen.findByRole('link', { name: 'Gestione utenti' })).toHaveAttribute(
      'href',
      '/users',
    );
    expect(
      screen.queryByRole('link', { name: '+ Nuova richiesta di offerta' }),
    ).not.toBeInTheDocument();
    unmount();

    renderHome(['VIEWER']);
    expect(screen.queryByRole('link', { name: 'Gestione utenti' })).not.toBeInTheDocument();
    expect(
      screen.queryByRole('link', { name: '+ Nuova richiesta di offerta' }),
    ).not.toBeInTheDocument();
  });

  it('mostra gli Skeleton nei riquadri mentre i dati arrivano', () => {
    listOrdersMock.mockReturnValue(new Promise(() => {}));
    listIncidentsMock.mockReturnValue(new Promise(() => {}));
    listRfqsMock.mockReturnValue(new Promise(() => {}));
    renderHome(['BUYER']);

    const ordersPanel = screen.getByRole('region', { name: 'Ordini da gestire' });
    expect(within(ordersPanel).getByRole('status')).toHaveAttribute('aria-busy', 'true');
    expect(ordersPanel.querySelectorAll('.animate-pulse')).toHaveLength(2);
    expect(
      within(
        screen.getByRole('region', { name: 'Incidenti aperti e prossime richieste' }),
      ).getByRole('status'),
    ).toBeInTheDocument();
  });

  it('in errore mostra ProblemAlert con il codice vero e «Riprova»', async () => {
    listOrdersMock.mockRejectedValue(
      apiError(500, 'internal_error', 'Errore nel caricamento degli ordini.'),
    );
    renderHome(['BUYER']);

    expect(
      await screen.findByText('Impossibile caricare gli ordini da gestire'),
    ).toBeInTheDocument();
    expect(screen.getByText('Errore nel caricamento degli ordini.')).toBeInTheDocument();
    expect(screen.getByText('internal_error')).toBeInTheDocument();

    const daApprovare = screen.getByRole('link', { name: /Ordini da approvare/ });
    expect(daApprovare).toHaveTextContent('—');
    expect(daApprovare.querySelector('[aria-hidden="true"]')).toHaveClass('bg-border');
    expect(daApprovare.querySelector('[aria-hidden="true"]')).not.toHaveClass('bg-warning');

    const callsBefore = listOrdersMock.mock.calls.length;
    fireEvent.click(screen.getByRole('button', { name: /Riprova/ }));
    expect(listOrdersMock.mock.calls.length).toBeGreaterThan(callsBefore);
  });
});
