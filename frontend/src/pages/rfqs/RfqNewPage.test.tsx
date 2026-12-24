import { fireEvent, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { createRfq, listProducts, listSuppliers } from '../../api/endpoints';
import { pageOf, product, rfqDetail, supplier } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { RfqNewPage } from './RfqNewPage';

vi.mock('../../api/endpoints', () => ({
  createRfq: vi.fn(),
  listProducts: vi.fn(),
  listSuppliers: vi.fn(),
}));

const createRfqMock = vi.mocked(createRfq);
const listProductsMock = vi.mocked(listProducts);
const listSuppliersMock = vi.mocked(listSuppliers);

async function renderNew() {
  const view = renderScreen(<RfqNewPage />, {
    path: '/rfqs/new',
    route: '/rfqs/new',
    extraRoutes: [{ path: '/rfqs/:rfqId', element: <div>Dettaglio richiesta</div> }],
  });
  await screen.findByLabelText('Titolo');
  return view;
}

describe('RfqNewPage', () => {
  beforeEach(() => {
    createRfqMock.mockReset();
    listProductsMock.mockReset();
    listSuppliersMock.mockReset();
    listProductsMock.mockResolvedValue(pageOf([product()]));
    listSuppliersMock.mockResolvedValue(pageOf([supplier()]));
  });

  it('crea la richiesta con righe e fornitori e apre il dettaglio', async () => {
    const user = userEvent.setup();
    createRfqMock.mockResolvedValue(rfqDetail());
    await renderNew();

    await user.type(screen.getByLabelText('Titolo'), 'Materiale di consumo');
    await user.type(screen.getByLabelText('Descrizione'), 'Per il magazzino');
    fireEvent.change(screen.getByLabelText('Scadenza per le offerte'), {
      target: { value: '2026-12-31' },
    });
    await user.selectOptions(screen.getByLabelText('Prodotto'), 'product-1');
    await user.type(screen.getByLabelText('Quantità'), '2,5');
    await user.type(screen.getByLabelText('Nota (facoltativa)'), 'Consegna urgente');
    await user.click(screen.getByRole('checkbox', { name: /Forniture Gamma/ }));

    await user.click(screen.getByRole('button', { name: 'Crea richiesta di offerta' }));

    await waitFor(() =>
      expect(createRfqMock).toHaveBeenCalledWith({
        title: 'Materiale di consumo',
        description: 'Per il magazzino',
        dueDate: '2026-12-31',
        lines: [{ productId: 'product-1', quantity: 2.5, note: 'Consegna urgente' }],
        suppliers: ['supplier-1'],
      }),
    );
    expect(await screen.findByText('Dettaglio richiesta')).toBeInTheDocument();
  });

  it('non invia nulla se mancano titolo, prodotto o quantità e mostra i messaggi', async () => {
    const user = userEvent.setup();
    await renderNew();

    await user.click(screen.getByRole('button', { name: 'Crea richiesta di offerta' }));

    expect(await screen.findByText('Il titolo è obbligatorio')).toBeInTheDocument();
    expect(screen.getByText('Il prodotto è obbligatorio')).toBeInTheDocument();
    expect(screen.getByText('La quantità è obbligatoria')).toBeInTheDocument();
    expect(createRfqMock).not.toHaveBeenCalled();
  });

  it('rifiuta una quantità non numerica', async () => {
    const user = userEvent.setup();
    await renderNew();

    await user.type(screen.getByLabelText('Titolo'), 'Materiale di consumo');
    await user.selectOptions(screen.getByLabelText('Prodotto'), 'product-1');
    await user.type(screen.getByLabelText('Quantità'), 'zero');
    await user.click(screen.getByRole('button', { name: 'Crea richiesta di offerta' }));

    expect(
      await screen.findByText('La quantità deve essere un numero maggiore di zero'),
    ).toBeInTheDocument();
    expect(createRfqMock).not.toHaveBeenCalled();
  });

  it('aggiunge e rimuove righe (mai sotto una)', async () => {
    const user = userEvent.setup();
    await renderNew();

    expect(screen.getByRole('button', { name: 'Rimuovi la riga 1' })).toBeDisabled();
    await user.click(screen.getByRole('button', { name: 'Aggiungi riga' }));

    expect(screen.getByRole('button', { name: 'Rimuovi la riga 1' })).toBeEnabled();
    expect(screen.getByRole('button', { name: 'Rimuovi la riga 2' })).toBeEnabled();

    await user.click(screen.getByRole('button', { name: 'Rimuovi la riga 2' }));
    expect(screen.getByRole('button', { name: 'Rimuovi la riga 1' })).toBeDisabled();
  });

  it('gli errori del server vanno sotto i campi corrispondenti, il resto nel riepilogo', async () => {
    const user = userEvent.setup();
    createRfqMock.mockRejectedValue(
      apiError(400, 'validation_failed', 'Validazione non riuscita', [
        { field: 'title', message: 'Titolo rifiutato dal server' },
        { field: 'lines[0].quantity', message: 'Quantità rifiutata dal server' },
        { field: 'lines', message: 'La richiesta deve avere almeno una riga' },
      ]),
    );
    await renderNew();

    await user.type(screen.getByLabelText('Titolo'), 'Materiale di consumo');
    await user.selectOptions(screen.getByLabelText('Prodotto'), 'product-1');
    await user.type(screen.getByLabelText('Quantità'), '5');
    await user.click(screen.getByRole('button', { name: 'Crea richiesta di offerta' }));

    expect(await screen.findByText('Titolo rifiutato dal server')).toBeInTheDocument();
    expect(screen.getByText('Quantità rifiutata dal server')).toBeInTheDocument();
    expect(screen.getByLabelText('Titolo')).toHaveAttribute('aria-invalid', 'true');

    const alert = screen.getByRole('alert');
    expect(alert).toHaveTextContent('Impossibile salvare la richiesta di offerta');
    expect(alert).toHaveTextContent('validation_failed');
    expect(alert).toHaveTextContent('lines');
    expect(alert).toHaveTextContent('La richiesta deve avere almeno una riga');
  });

  it('un errore senza campi (500) si mostra con il codice vero', async () => {
    const user = userEvent.setup();
    createRfqMock.mockRejectedValue(apiError(500, 'internal_error', 'Errore interno del server'));
    await renderNew();

    await user.type(screen.getByLabelText('Titolo'), 'Materiale di consumo');
    await user.selectOptions(screen.getByLabelText('Prodotto'), 'product-1');
    await user.type(screen.getByLabelText('Quantità'), '5');
    await user.click(screen.getByRole('button', { name: 'Crea richiesta di offerta' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('internal_error');
    expect(alert).toHaveTextContent('Errore interno del server');
  });
});
