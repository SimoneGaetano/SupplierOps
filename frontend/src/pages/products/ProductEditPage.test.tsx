import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getProduct, updateProduct } from '../../api/endpoints';
import { product } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { ProductEditPage } from './ProductEditPage';

vi.mock('../../api/endpoints', () => ({
  getProduct: vi.fn(),
  updateProduct: vi.fn(),
}));

const getProductMock = vi.mocked(getProduct);
const updateProductMock = vi.mocked(updateProduct);

function renderEditProduct() {
  return renderScreen(<ProductEditPage />, {
    path: '/products/:productId/edit',
    route: '/products/product-1/edit',
    extraRoutes: [{ path: '/products/:productId', element: <div>Dettaglio prodotto</div> }],
  });
}

describe('ProductEditPage', () => {
  beforeEach(() => {
    getProductMock.mockReset();
    updateProductMock.mockReset();
  });

  it('precompila i campi e salva con PATCH, compresa la disattivazione', async () => {
    const user = userEvent.setup();
    getProductMock.mockResolvedValue(product({ description: 'Guanti in nitrile' }));
    updateProductMock.mockResolvedValue(product({ active: false }));
    renderEditProduct();

    const sku = await screen.findByLabelText('SKU');
    expect(sku).toHaveValue('DEMO-001');
    expect(screen.getByLabelText('Nome')).toHaveValue('Guanti da lavoro');
    expect(screen.getByLabelText('Descrizione (facoltativa)')).toHaveValue('Guanti in nitrile');
    expect(screen.getByLabelText('Unità di misura')).toHaveValue('PACK');

    await user.selectOptions(screen.getByLabelText('Unità di misura'), 'PIECE');
    await user.click(screen.getByLabelText('Prodotto attivo'));
    await user.click(screen.getByRole('button', { name: 'Salva modifiche' }));

    await waitFor(() =>
      expect(updateProductMock).toHaveBeenCalledWith('product-1', {
        sku: 'DEMO-001',
        name: 'Guanti da lavoro',
        description: 'Guanti in nitrile',
        unitOfMeasure: 'PIECE',
        active: false,
      }),
    );
    expect(await screen.findByText('Dettaglio prodotto')).toBeInTheDocument();
  });

  it('lo SKU già usato si mostra col codice product_sku_already_exists', async () => {
    const user = userEvent.setup();
    getProductMock.mockResolvedValue(product());
    updateProductMock.mockRejectedValue(
      apiError(409, 'product_sku_already_exists', 'Esiste già un prodotto con questo SKU'),
    );
    renderEditProduct();

    await screen.findByLabelText('SKU');
    await user.click(screen.getByRole('button', { name: 'Salva modifiche' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('product_sku_already_exists');
  });
});
