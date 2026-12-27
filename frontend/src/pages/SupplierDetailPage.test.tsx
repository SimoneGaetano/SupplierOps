import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { deleteSupplierContact, getSupplier, updateSupplier } from '../api/endpoints';
import { supplier, supplierDetail } from '../test/fixtures';
import { renderScreen } from '../test/helpers';
import { SupplierDetailPage } from './SupplierDetailPage';

vi.mock('../api/endpoints', () => ({
  deleteSupplierContact: vi.fn(),
  getSupplier: vi.fn(),
  updateSupplier: vi.fn(),
}));

const getSupplierMock = vi.mocked(getSupplier);
const deleteSupplierContactMock = vi.mocked(deleteSupplierContact);
const updateSupplierMock = vi.mocked(updateSupplier);

function renderSupplierDetail(roles: string[] = ['BUYER']) {
  return renderScreen(<SupplierDetailPage />, {
    path: '/suppliers/:supplierId',
    route: '/suppliers/supplier-1',
    roles,
  });
}

describe('SupplierDetailPage', () => {
  beforeEach(() => {
    getSupplierMock.mockReset();
    deleteSupplierContactMock.mockReset();
    updateSupplierMock.mockReset();
  });

  it('BUYER vede modifica, aggiunta e azioni sui contatti; VIEWER e ADMIN no', async () => {
    getSupplierMock.mockResolvedValue(supplierDetail());
    const buyerView = renderSupplierDetail(['BUYER']);
    expect(await screen.findByRole('link', { name: 'Modifica fornitore' })).toHaveAttribute(
      'href',
      '/suppliers/supplier-1/edit',
    );
    expect(screen.getByRole('link', { name: 'Aggiungi contatto' })).toHaveAttribute(
      'href',
      '/suppliers/supplier-1/contacts/new',
    );
    expect(screen.getByRole('link', { name: 'Modifica' })).toHaveAttribute(
      'href',
      '/suppliers/supplier-1/contacts/contact-1/edit',
    );
    expect(screen.getByRole('button', { name: 'Elimina Giulia Bianchi' })).toBeInTheDocument();
    buyerView.unmount();

    for (const roles of [['VIEWER'], ['ADMIN']]) {
      const view = renderSupplierDetail(roles);
      expect(await screen.findByText('Giulia Bianchi')).toBeInTheDocument();
      expect(screen.queryByRole('link', { name: 'Modifica fornitore' })).not.toBeInTheDocument();
      expect(screen.queryByRole('link', { name: 'Aggiungi contatto' })).not.toBeInTheDocument();
      expect(
        screen.queryByRole('button', { name: 'Elimina Giulia Bianchi' }),
      ).not.toBeInTheDocument();
      view.unmount();
    }
  });

  it('disattiva il fornitore solo dopo la conferma e manda solo il cambio di stato', async () => {
    const user = userEvent.setup();
    getSupplierMock.mockResolvedValue(supplierDetail());
    updateSupplierMock.mockResolvedValue(supplier({ active: false }));
    renderSupplierDetail();

    await user.click(await screen.findByRole('button', { name: 'Disattiva fornitore' }));
    const dialog = screen.getByRole('dialog', { name: 'Disattivare il fornitore?' });
    expect(updateSupplierMock).not.toHaveBeenCalled();
    await user.click(within(dialog).getByRole('button', { name: 'Disattiva fornitore' }));

    await waitFor(() =>
      expect(updateSupplierMock).toHaveBeenCalledWith('supplier-1', { active: false }),
    );
  });

  it('elimina il contatto solo dopo la conferma nel pannello', async () => {
    const user = userEvent.setup();
    getSupplierMock.mockResolvedValue(supplierDetail());
    deleteSupplierContactMock.mockResolvedValue(undefined);
    renderSupplierDetail();

    await user.click(await screen.findByRole('button', { name: 'Elimina Giulia Bianchi' }));
    const dialog = screen.getByRole('dialog', { name: 'Eliminare il contatto?' });
    expect(deleteSupplierContactMock).not.toHaveBeenCalled();

    await user.click(within(dialog).getByRole('button', { name: 'Elimina contatto' }));
    await waitFor(() =>
      expect(deleteSupplierContactMock).toHaveBeenCalledWith('supplier-1', 'contact-1'),
    );
    await waitFor(() =>
      expect(
        screen.queryByRole('dialog', { name: 'Eliminare il contatto?' }),
      ).not.toBeInTheDocument(),
    );
  });
});
