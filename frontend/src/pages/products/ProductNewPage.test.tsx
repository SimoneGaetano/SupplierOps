import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { createProduct } from '../../api/endpoints';
import { product } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { ProductNewPage } from './ProductNewPage';

vi.mock('../../api/endpoints', () => ({ createProduct: vi.fn() }));

const createProductMock = vi.mocked(createProduct);

function renderNewProduct() {
  return renderScreen(<ProductNewPage />, {
    path: '/products/new',
    route: '/products/new',
    extraRoutes: [{ path: '/products/:productId', element: <div>Dettaglio prodotto</div> }],
  });
}

describe('ProductNewPage', () => {
  beforeEach(() => {
    createProductMock.mockReset();
  });

  it('richiede SKU e nome', async () => {
    const user = userEvent.setup();
    renderNewProduct();

    await user.click(screen.getByRole('button', { name: 'Crea prodotto' }));
    expect(await screen.findByText('Lo SKU è obbligatorio')).toBeInTheDocument();
    expect(screen.getByText('Il nome è obbligatorio')).toBeInTheDocument();
    expect(createProductMock).not.toHaveBeenCalled();
  });

  it('crea il prodotto con unità di misura e descrizione, poi apre il dettaglio', async () => {
    const user = userEvent.setup();
    createProductMock.mockResolvedValue(product());
    renderNewProduct();

    await user.type(screen.getByLabelText('SKU'), 'demo-005');
    await user.type(screen.getByLabelText('Nome'), 'Nastro adesivo');
    await user.selectOptions(screen.getByLabelText('Unità di misura'), 'BOX');
    await user.type(screen.getByLabelText('Descrizione (facoltativa)'), 'Rotolo 50 mm');
    await user.click(screen.getByRole('button', { name: 'Crea prodotto' }));

    await waitFor(() =>
      expect(createProductMock).toHaveBeenCalledWith({
        sku: 'demo-005',
        name: 'Nastro adesivo',
        description: 'Rotolo 50 mm',
        unitOfMeasure: 'BOX',
      }),
    );
    expect(await screen.findByText('Dettaglio prodotto')).toBeInTheDocument();
  });

  it('lo SKU duplicato si mostra col codice product_sku_already_exists', async () => {
    const user = userEvent.setup();
    createProductMock.mockRejectedValue(
      apiError(409, 'product_sku_already_exists', 'Esiste già un prodotto con questo SKU'),
    );
    renderNewProduct();

    await user.type(screen.getByLabelText('SKU'), 'DEMO-001');
    await user.type(screen.getByLabelText('Nome'), 'Doppione');
    await user.click(screen.getByRole('button', { name: 'Crea prodotto' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('product_sku_already_exists');
  });
});
