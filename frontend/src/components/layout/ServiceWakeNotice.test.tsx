import { QueryClient, QueryClientProvider, useQuery } from '@tanstack/react-query';
import { act, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { ServiceWakeNotice } from './ServiceWakeNotice';

/** Una richiesta che non risponde mai: serve a simulare il servizio in riattivazione. */
function PendingRequest() {
  useQuery({ queryKey: ['lenta'], queryFn: () => new Promise(() => {}) });
  return null;
}

function renderNotice(withPending: boolean) {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false, gcTime: 0 } } });
  return render(
    <QueryClientProvider client={client}>
      {withPending && <PendingRequest />}
      <ServiceWakeNotice />
    </QueryClientProvider>,
  );
}

describe('ServiceWakeNotice', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('compare solo se una richiesta resta in attesa oltre ~4 secondi', () => {
    vi.useFakeTimers();
    renderNotice(true);

    act(() => {
      vi.advanceTimersByTime(3000);
    });
    expect(screen.queryByRole('status')).not.toBeInTheDocument();

    act(() => {
      vi.advanceTimersByTime(1200);
    });
    expect(screen.getByRole('status')).toHaveTextContent('Il servizio si sta riattivando…');
  });

  it('senza richieste in corso non compare', () => {
    vi.useFakeTimers();
    renderNotice(false);

    act(() => {
      vi.advanceTimersByTime(6000);
    });
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });
});
