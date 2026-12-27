import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getProduct, updateProduct } from '../api/endpoints';
import { product } from '../test/fixtures';
import { renderScreen } from '../test/helpers';
import { ProductDetailPage } from './ProductDetailPage';

vi.mock('../api/endpoints', () => ({
  getProduct: vi.fn(),
  updateProduct: vi.fn(),
}));

const getProductMock = vi.mocked(getProduct);
const updateProductMock = vi.mocked(updateProduct);

function renderProductDetail(roles: string[] = ['BUYER']) {
  return renderScreen(<ProductDetailPage />, {
    path: '/products/:productId',
    route: '/products/product-1',
    roles,
  });
}

describe('ProductDetailPage', () => {
  beforeEach(() => {
    getProductMock.mockReset();
    updateProductMock.mockReset();
  });

  it('BUYER vede modifica e disattivazione; VIEWER no', async () => {
    getProductMock.mockResolvedValue(product());
    const buyerView = renderProductDetail(['BUYER']);
    expect(await screen.findByRole('link', { name: 'Modifica prodotto' })).toHaveAttribute(
      'href',
      '/products/product-1/edit',
    );
    expect(screen.getByRole('button', { name: 'Disattiva prodotto' })).toBeInTheDocument();
    buyerView.unmount();

    renderProductDetail(['VIEWER']);
    expect(await screen.findByText('Guanti da lavoro')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Disattiva prodotto' })).not.toBeInTheDocument();
  });

  it('disattiva il prodotto solo dopo la conferma', async () => {
    const user = userEvent.setup();
    getProductMock.mockResolvedValue(product());
    updateProductMock.mockResolvedValue(product({ active: false }));
    renderProductDetail();

    await user.click(await screen.findByRole('button', { name: 'Disattiva prodotto' }));
    const dialog = screen.getByRole('dialog', { name: 'Disattivare il prodotto?' });
    expect(updateProductMock).not.toHaveBeenCalled();
    await user.click(within(dialog).getByRole('button', { name: 'Disattiva prodotto' }));

    await waitFor(() =>
      expect(updateProductMock).toHaveBeenCalledWith('product-1', { active: false }),
    );
  });
});
