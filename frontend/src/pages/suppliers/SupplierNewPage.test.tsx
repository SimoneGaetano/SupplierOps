import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { createSupplier } from '../../api/endpoints';
import { supplier } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { SupplierNewPage } from './SupplierNewPage';

vi.mock('../../api/endpoints', () => ({ createSupplier: vi.fn() }));

const createSupplierMock = vi.mocked(createSupplier);

function renderNewSupplier() {
  return renderScreen(<SupplierNewPage />, {
    path: '/suppliers/new',
    route: '/suppliers/new',
    extraRoutes: [{ path: '/suppliers/:supplierId', element: <div>Dettaglio fornitore</div> }],
  });
}

describe('SupplierNewPage', () => {
  beforeEach(() => {
    createSupplierMock.mockReset();
  });

  it('valida ragione sociale, partita IVA e codice paese', async () => {
    const user = userEvent.setup();
    renderNewSupplier();

    await user.click(screen.getByRole('button', { name: 'Crea fornitore' }));
    expect(await screen.findByText('Il nome è obbligatorio')).toBeInTheDocument();
    expect(screen.getByText('La partita IVA è obbligatoria')).toBeInTheDocument();
    expect(createSupplierMock).not.toHaveBeenCalled();

    await user.type(screen.getByLabelText('Ragione sociale'), 'Nuovo Fornitore S.r.l.');
    await user.type(screen.getByLabelText('Partita IVA'), 'ab');
    await user.clear(screen.getByLabelText('Codice paese (ISO 3166-1 alpha-2)'));
    await user.type(screen.getByLabelText('Codice paese (ISO 3166-1 alpha-2)'), 'ITA');
    await user.click(screen.getByRole('button', { name: 'Crea fornitore' }));

    expect(
      await screen.findByText(
        'La partita IVA deve contenere da 4 a 40 caratteri tra lettere, cifre e spazi',
      ),
    ).toBeInTheDocument();
    expect(
      screen.getByText('Il codice paese deve avere 2 lettere (ISO 3166-1 alpha-2)'),
    ).toBeInTheDocument();
    expect(createSupplierMock).not.toHaveBeenCalled();
  });

  it('crea il fornitore con i campi facoltativi vuoti come null e apre il dettaglio', async () => {
    const user = userEvent.setup();
    createSupplierMock.mockResolvedValue(supplier());
    renderNewSupplier();

    await user.type(screen.getByLabelText('Ragione sociale'), 'Nuovo Fornitore S.r.l.');
    await user.type(screen.getByLabelText('Partita IVA'), 'IT 123 456 78901');
    await user.type(screen.getByLabelText('Città'), 'Torino');
    await user.click(screen.getByRole('button', { name: 'Crea fornitore' }));

    await waitFor(() =>
      expect(createSupplierMock).toHaveBeenCalledWith({
        name: 'Nuovo Fornitore S.r.l.',
        vatNumber: 'IT 123 456 78901',
        email: null,
        phone: null,
        addressLine: null,
        city: 'Torino',
        postalCode: null,
        countryCode: 'IT',
      }),
    );
    expect(await screen.findByText('Dettaglio fornitore')).toBeInTheDocument();
  });

  it('la partita IVA duplicata si mostra col codice supplier_vat_already_exists', async () => {
    const user = userEvent.setup();
    createSupplierMock.mockRejectedValue(
      apiError(
        409,
        'supplier_vat_already_exists',
        'Esiste già un fornitore con questa partita IVA',
      ),
    );
    renderNewSupplier();

    await user.type(screen.getByLabelText('Ragione sociale'), 'Doppione S.r.l.');
    await user.type(screen.getByLabelText('Partita IVA'), 'IT11111111111');
    await user.click(screen.getByRole('button', { name: 'Crea fornitore' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('supplier_vat_already_exists');
  });
});
