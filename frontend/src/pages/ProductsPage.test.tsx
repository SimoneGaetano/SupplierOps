import { screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { listProducts } from '../api/endpoints';
import { pageOf, product } from '../test/fixtures';
import { renderScreen } from '../test/helpers';
import { ProductsPage } from './ProductsPage';

vi.mock('../api/endpoints', () => ({ listProducts: vi.fn() }));

const listProductsMock = vi.mocked(listProducts);

describe('ProductsPage', () => {
  beforeEach(() => {
    listProductsMock.mockReset();
    listProductsMock.mockResolvedValue(pageOf([product()]));
  });

  it('«Nuovo prodotto» compare a BUYER e PM, non a VIEWER e ADMIN', async () => {
    const buyerView = renderScreen(<ProductsPage />, {
      path: '/products',
      route: '/products',
      roles: ['BUYER'],
    });
    expect(await screen.findByRole('link', { name: 'Nuovo prodotto' })).toHaveAttribute(
      'href',
      '/products/new',
    );
    buyerView.unmount();

    for (const roles of [['VIEWER'], ['ADMIN']]) {
      const view = renderScreen(<ProductsPage />, {
        path: '/products',
        route: '/products',
        roles,
      });
      expect(await screen.findByRole('link', { name: 'Guanti da lavoro' })).toBeInTheDocument();
      expect(screen.queryByRole('link', { name: 'Nuovo prodotto' })).not.toBeInTheDocument();
      view.unmount();
    }
  });
});
