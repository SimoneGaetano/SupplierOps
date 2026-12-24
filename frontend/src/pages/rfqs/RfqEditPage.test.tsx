import { fireEvent, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import {
  getRfq,
  listProducts,
  listSuppliers,
  replaceRfqLines,
  replaceRfqSuppliers,
  updateRfq,
} from '../../api/endpoints';
import { pageOf, product, RFQ_ID, rfqDetail, supplier } from '../../test/fixtures';
import { renderScreen } from '../../test/helpers';
import { RfqEditPage } from './RfqEditPage';

vi.mock('../../api/endpoints', () => ({
  getRfq: vi.fn(),
  listProducts: vi.fn(),
  listSuppliers: vi.fn(),
  replaceRfqLines: vi.fn(),
  replaceRfqSuppliers: vi.fn(),
  updateRfq: vi.fn(),
}));

const getRfqMock = vi.mocked(getRfq);
const listProductsMock = vi.mocked(listProducts);
const listSuppliersMock = vi.mocked(listSuppliers);
const updateRfqMock = vi.mocked(updateRfq);
const replaceRfqLinesMock = vi.mocked(replaceRfqLines);
const replaceRfqSuppliersMock = vi.mocked(replaceRfqSuppliers);

function renderEdit() {
  return renderScreen(<RfqEditPage />, {
    path: '/rfqs/:rfqId/edit',
    route: `/rfqs/${RFQ_ID}/edit`,
    extraRoutes: [{ path: '/rfqs/:rfqId', element: <div>Dettaglio richiesta</div> }],
  });
}

describe('RfqEditPage', () => {
  beforeEach(() => {
    getRfqMock.mockReset();
    listProductsMock.mockReset();
    listSuppliersMock.mockReset();
    updateRfqMock.mockReset();
    replaceRfqLinesMock.mockReset();
    replaceRfqSuppliersMock.mockReset();
    getRfqMock.mockResolvedValue(rfqDetail());
    listProductsMock.mockResolvedValue(
      pageOf([product(), product({ id: 'product-2', sku: 'DEMO-002', name: 'Rondelle M8' })]),
    );
    listSuppliersMock.mockResolvedValue(pageOf([supplier()]));
  });

  it('precompila la bozza e salva intestazione, righe e fornitori', async () => {
    const user = userEvent.setup();
    updateRfqMock.mockResolvedValue(rfqDetail());
    replaceRfqLinesMock.mockResolvedValue(rfqDetail());
    replaceRfqSuppliersMock.mockResolvedValue(rfqDetail());
    renderEdit();

    expect(await screen.findByLabelText('Titolo')).toHaveValue('Materiale di consumo');
    expect(screen.getByRole('checkbox', { name: /Forniture Gamma/ })).toBeChecked();
    expect(screen.getByLabelText('Quantità', { selector: '#rfq-line-0-quantity' })).toHaveValue(
      '10',
    );

    await user.clear(screen.getByLabelText('Titolo'));
    await user.type(screen.getByLabelText('Titolo'), 'Materiale di consumo rivisto');
    fireEvent.change(screen.getByLabelText('Quantità', { selector: '#rfq-line-1-quantity' }), {
      target: { value: '150,5' },
    });
    await user.click(screen.getByRole('button', { name: 'Salva modifiche' }));

    await waitFor(() =>
      expect(updateRfqMock).toHaveBeenCalledWith(RFQ_ID, {
        title: 'Materiale di consumo rivisto',
        description: 'Richiesta di prova',
        dueDate: '2026-12-31',
      }),
    );
    await waitFor(() =>
      expect(replaceRfqLinesMock).toHaveBeenCalledWith(RFQ_ID, [
        { productId: 'product-1', quantity: 10, note: null },
        { productId: 'product-2', quantity: 150.5, note: 'Zincate' },
      ]),
    );
    await waitFor(() =>
      expect(replaceRfqSuppliersMock).toHaveBeenCalledWith(RFQ_ID, ['supplier-1']),
    );
    expect(await screen.findByText('Dettaglio richiesta')).toBeInTheDocument();
  });

  it('fuori dalla bozza non mostra il modulo e spiega il motivo', async () => {
    getRfqMock.mockResolvedValue(rfqDetail({ status: 'SENT' }));
    renderEdit();

    expect(await screen.findByText('La richiesta non è più in bozza')).toBeInTheDocument();
    expect(screen.queryByLabelText('Titolo')).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Salva modifiche' })).not.toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Apri la richiesta' })).toHaveAttribute(
      'href',
      `/rfqs/${RFQ_ID}`,
    );
  });
});
