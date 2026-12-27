import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getSupplier, updateSupplierContact } from '../../api/endpoints';
import { supplierContact, supplierDetail } from '../../test/fixtures';
import { renderScreen } from '../../test/helpers';
import { SupplierContactEditPage } from './SupplierContactEditPage';

vi.mock('../../api/endpoints', () => ({
  getSupplier: vi.fn(),
  updateSupplierContact: vi.fn(),
}));

const getSupplierMock = vi.mocked(getSupplier);
const updateSupplierContactMock = vi.mocked(updateSupplierContact);

function renderEditContact(contactId = 'contact-1') {
  return renderScreen(<SupplierContactEditPage />, {
    path: '/suppliers/:supplierId/contacts/:contactId/edit',
    route: `/suppliers/supplier-1/contacts/${contactId}/edit`,
    extraRoutes: [{ path: '/suppliers/:supplierId', element: <div>Dettaglio fornitore</div> }],
  });
}

describe('SupplierContactEditPage', () => {
  beforeEach(() => {
    getSupplierMock.mockReset();
    updateSupplierContactMock.mockReset();
  });

  it('precompila i campi e salva le modifiche con PATCH', async () => {
    const user = userEvent.setup();
    getSupplierMock.mockResolvedValue(supplierDetail());
    updateSupplierContactMock.mockResolvedValue(supplierContact());
    renderEditContact();

    const fullName = await screen.findByLabelText('Nome e cognome');
    expect(fullName).toHaveValue('Giulia Bianchi');
    expect(screen.getByLabelText('Email')).toHaveValue('giulia.bianchi@gamma.example');

    await user.clear(fullName);
    await user.type(fullName, 'Giulia Rossi');
    await user.click(screen.getByRole('button', { name: 'Salva modifiche' }));

    await waitFor(() =>
      expect(updateSupplierContactMock).toHaveBeenCalledWith('supplier-1', 'contact-1', {
        fullName: 'Giulia Rossi',
        email: 'giulia.bianchi@gamma.example',
        phone: '+39 02 1234567',
        jobTitle: 'Responsabile vendite',
        primaryContact: true,
      }),
    );
    expect(await screen.findByText('Dettaglio fornitore')).toBeInTheDocument();
  });

  it('un contatto che non appartiene al fornitore mostra «Contatto non trovato»', async () => {
    getSupplierMock.mockResolvedValue(supplierDetail());
    renderEditContact('contact-sconosciuto');

    expect(await screen.findByText('Contatto non trovato')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Salva modifiche' })).not.toBeInTheDocument();
  });
});
