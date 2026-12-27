import { screen } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { getDelivery } from '../../api/endpoints';
import { DELIVERY_ID, deliveryDetail } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { DeliveryDetailPage } from './DeliveryDetailPage';

vi.mock('../../api/endpoints', () => ({ getDelivery: vi.fn() }));

const getDeliveryMock = vi.mocked(getDelivery);

function renderDelivery() {
  return renderScreen(<DeliveryDetailPage />, {
    path: '/deliveries/:deliveryId',
    route: `/deliveries/${DELIVERY_ID}`,
  });
}

describe('DeliveryDetailPage', () => {
  beforeEach(() => {
    getDeliveryMock.mockReset();
  });

  it('mostra data, nota, righe con quantità consegnata e il collegamento all’ordine', async () => {
    getDeliveryMock.mockResolvedValue(deliveryDetail());
    renderDelivery();

    expect(await screen.findByRole('heading', { name: 'Consegna' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Ordine PO-2026-000001' })).toHaveAttribute(
      'href',
      '/orders/order-1',
    );
    expect(screen.getByText('Consegna parziale')).toBeInTheDocument();
    expect(screen.getByText('Guanti da lavoro')).toBeInTheDocument();
    expect(screen.getByText('DEMO-001')).toBeInTheDocument();
  });

  it('una consegna inesistente mostra il codice vero e «Riprova»', async () => {
    getDeliveryMock.mockRejectedValue(apiError(404, 'not_found', 'Consegna non trovata'));
    renderDelivery();

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Impossibile caricare la consegna');
    expect(alert).toHaveTextContent('not_found');
    expect(screen.getByRole('button', { name: /Riprova/ })).toBeInTheDocument();
  });
});
