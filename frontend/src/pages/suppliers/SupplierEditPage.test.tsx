import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getSupplier, updateSupplier } from '../../api/endpoints';
import { supplier, supplierDetail } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { SupplierEditPage } from './SupplierEditPage';

vi.mock('../../api/endpoints', () => ({
  getSupplier: vi.fn(),
  updateSupplier: vi.fn(),
}));

const getSupplierMock = vi.mocked(getSupplier);
const updateSupplierMock = vi.mocked(updateSupplier);

function renderEditSupplier() {
  return renderScreen(<SupplierEditPage />, {
    path: '/suppliers/:supplierId/edit',
    route: '/suppliers/supplier-1/edit',
    extraRoutes: [{ path: '/suppliers/:supplierId', element: <div>Dettaglio fornitore</div> }],
  });
}

describe('SupplierEditPage', () => {
  beforeEach(() => {
    getSupplierMock.mockReset();
    updateSupplierMock.mockReset();
  });

  it('precompila i campi e salva con PATCH, compresa la disattivazione', async () => {
    const user = userEvent.setup();
    getSupplierMock.mockResolvedValue(supplierDetail());
    updateSupplierMock.mockResolvedValue(supplier({ active: false }));
    renderEditSupplier();

    const nameInput = await screen.findByLabelText('Ragione sociale');
    expect(nameInput).toHaveValue('Forniture Gamma S.r.l.');
    expect(screen.getByLabelText('Partita IVA')).toHaveValue('IT11111111111');
    expect(screen.getByLabelText('Città')).toHaveValue('Milano');

    await user.clear(nameInput);
    await user.type(nameInput, 'Forniture Gamma Due S.r.l.');
    await user.click(screen.getByLabelText('Fornitore attivo'));
    await user.click(screen.getByRole('button', { name: 'Salva modifiche' }));

    await waitFor(() =>
      expect(updateSupplierMock).toHaveBeenCalledWith('supplier-1', {
        name: 'Forniture Gamma Due S.r.l.',
        vatNumber: 'IT11111111111',
        email: '',
        phone: '',
        addressLine: '',
        city: 'Milano',
        postalCode: '',
        countryCode: 'IT',
        active: false,
      }),
    );
    expect(await screen.findByText('Dettaglio fornitore')).toBeInTheDocument();
  });

  it('la partita IVA già usata si mostra col codice supplier_vat_already_exists', async () => {
    const user = userEvent.setup();
    getSupplierMock.mockResolvedValue(supplierDetail());
    updateSupplierMock.mockRejectedValue(
      apiError(
        409,
        'supplier_vat_already_exists',
        'Esiste già un fornitore con questa partita IVA',
      ),
    );
    renderEditSupplier();

    await screen.findByLabelText('Ragione sociale');
    await user.click(screen.getByRole('button', { name: 'Salva modifiche' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('supplier_vat_already_exists');
  });

  it('un fornitore inesistente mostra il codice vero e «Riprova»', async () => {
    getSupplierMock.mockRejectedValue(apiError(404, 'not_found', 'Fornitore non trovato'));
    renderEditSupplier();

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('not_found');
    expect(screen.getByRole('button', { name: /Riprova/ })).toBeInTheDocument();
  });
});
