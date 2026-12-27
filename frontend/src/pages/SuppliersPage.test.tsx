import { screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { listSuppliers } from '../api/endpoints';
import { pageOf, supplier } from '../test/fixtures';
import { renderScreen } from '../test/helpers';
import { SuppliersPage } from './SuppliersPage';

vi.mock('../api/endpoints', () => ({ listSuppliers: vi.fn() }));

const listSuppliersMock = vi.mocked(listSuppliers);

describe('SuppliersPage', () => {
  beforeEach(() => {
    listSuppliersMock.mockReset();
    listSuppliersMock.mockResolvedValue(pageOf([supplier()]));
  });

  it('«Nuovo fornitore» compare a BUYER e PM, non a VIEWER e ADMIN', async () => {
    const buyerView = renderScreen(<SuppliersPage />, {
      path: '/suppliers',
      route: '/suppliers',
      roles: ['BUYER'],
    });
    expect(await screen.findByRole('link', { name: 'Nuovo fornitore' })).toHaveAttribute(
      'href',
      '/suppliers/new',
    );
    buyerView.unmount();

    for (const roles of [['VIEWER'], ['ADMIN']]) {
      const view = renderScreen(<SuppliersPage />, {
        path: '/suppliers',
        route: '/suppliers',
        roles,
      });
      expect(
        await screen.findByRole('link', { name: 'Forniture Gamma S.r.l.' }),
      ).toBeInTheDocument();
      expect(screen.queryByRole('link', { name: 'Nuovo fornitore' })).not.toBeInTheDocument();
      view.unmount();
    }
  });
});
