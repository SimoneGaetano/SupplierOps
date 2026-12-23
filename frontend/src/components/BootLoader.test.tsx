import { act, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { BootLoader } from './BootLoader';

describe('BootLoader', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('annuncia il caricamento e mostra il messaggio di risveglio solo oltre ~2,5 secondi', () => {
    vi.useFakeTimers();
    render(<BootLoader />);

    const status = screen.getByRole('status');
    expect(status).toHaveTextContent('Caricamento');
    expect(status).not.toHaveTextContent('Sto svegliando il servizio');

    act(() => {
      vi.advanceTimersByTime(2000);
    });
    expect(screen.getByRole('status')).not.toHaveTextContent('Sto svegliando il servizio');

    act(() => {
      vi.advanceTimersByTime(600);
    });
    expect(screen.getByRole('status')).toHaveTextContent(
      'Sto svegliando il servizio: può richiedere fino a un minuto la prima volta',
    );
  });

  it('non disegna nessuna barra di progresso e ha il cubo a tre facce di loader.html', () => {
    vi.useFakeTimers();
    render(<BootLoader />);

    expect(screen.queryByRole('progressbar')).not.toBeInTheDocument();
    const cube = screen.getByRole('img', { name: 'Caricamento in corso' });
    expect(cube).toHaveAttribute('viewBox', '-8 -8 60 60');
    // Le tre facce del cubo del marchio che si compongono: cima, sinistra, destra.
    expect(cube.querySelectorAll('polygon.f')).toHaveLength(3);
    expect(cube.querySelectorAll('polygon.f.t')).toHaveLength(1);
    expect(cube.querySelectorAll('polygon.f.l')).toHaveLength(1);
    expect(cube.querySelectorAll('polygon.f.r')).toHaveLength(1);
  });
});
