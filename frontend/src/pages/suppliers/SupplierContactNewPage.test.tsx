import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { createSupplierContact, getSupplier } from '../../api/endpoints';
import { supplierContact, supplierDetail } from '../../test/fixtures';
import { renderScreen } from '../../test/helpers';
import { SupplierContactNewPage } from './SupplierContactNewPage';

vi.mock('../../api/endpoints', () => ({
  createSupplierContact: vi.fn(),
  getSupplier: vi.fn(),
}));

const getSupplierMock = vi.mocked(getSupplier);
const createSupplierContactMock = vi.mocked(createSupplierContact);

function renderNewContact() {
  return renderScreen(<SupplierContactNewPage />, {
    path: '/suppliers/:supplierId/contacts/new',
    route: '/suppliers/supplier-1/contacts/new',
    extraRoutes: [{ path: '/suppliers/:supplierId', element: <div>Dettaglio fornitore</div> }],
  });
}

describe('SupplierContactNewPage', () => {
  beforeEach(() => {
    getSupplierMock.mockReset();
    createSupplierContactMock.mockReset();
  });

  it('richiede nome ed email del contatto', async () => {
    const user = userEvent.setup();
    getSupplierMock.mockResolvedValue(supplierDetail());
    renderNewContact();

    await user.click(await screen.findByRole('button', { name: 'Aggiungi contatto' }));
    expect(await screen.findByText('Il nome del contatto è obbligatorio')).toBeInTheDocument();
    expect(screen.getByText("L'email del contatto è obbligatoria")).toBeInTheDocument();
    expect(createSupplierContactMock).not.toHaveBeenCalled();
  });

  it('aggiunge il contatto primario e torna al dettaglio del fornitore', async () => {
    const user = userEvent.setup();
    getSupplierMock.mockResolvedValue(supplierDetail());
    createSupplierContactMock.mockResolvedValue(supplierContact());
    renderNewContact();

    await user.type(await screen.findByLabelText('Nome e cognome'), 'Marco Verdi');
    await user.type(screen.getByLabelText('Email'), 'marco.verdi@gamma.example');
    await user.click(screen.getByLabelText('Contatto primario del fornitore'));
    await user.click(screen.getByRole('button', { name: 'Aggiungi contatto' }));

    await waitFor(() =>
      expect(createSupplierContactMock).toHaveBeenCalledWith('supplier-1', {
        fullName: 'Marco Verdi',
        email: 'marco.verdi@gamma.example',
        phone: null,
        jobTitle: null,
        primaryContact: true,
      }),
    );
    expect(await screen.findByText('Dettaglio fornitore')).toBeInTheDocument();
  });
});
