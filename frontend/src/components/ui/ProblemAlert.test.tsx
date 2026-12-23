import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';

import { ApiError } from '../../api/client';
import { ProblemAlert } from './ProblemAlert';

describe('ProblemAlert', () => {
  it('mostra il codice vero dell’API (mai codici inventati) e il pulsante Riprova', async () => {
    const user = userEvent.setup();
    const onRetry = vi.fn();
    render(
      <ProblemAlert
        error={new ApiError(500, 'internal_error', 'Errore interno del server')}
        title="Impossibile caricare i fornitori"
        onRetry={onRetry}
      />,
    );

    const alert = screen.getByRole('alert');
    expect(alert).toHaveTextContent('Impossibile caricare i fornitori');
    expect(alert).toHaveTextContent('Errore interno del server');
    expect(alert).toHaveTextContent('internal_error');
    expect(alert).not.toHaveTextContent('API-500');

    await user.click(screen.getByRole('button', { name: /Riprova/ }));
    expect(onRetry).toHaveBeenCalledTimes(1);
  });

  it('un conflitto di versione diventa il riquadro dedicato con «Ricarica dati»', async () => {
    const user = userEvent.setup();
    const onReload = vi.fn();
    render(
      <ProblemAlert
        error={new ApiError(409, 'version_conflict', 'I dati sono cambiati')}
        onRetry={onReload}
      />,
    );

    expect(screen.getByText('Dati modificati da un altro utente')).toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent('version_conflict');
    expect(screen.getByRole('alert')).toHaveTextContent('I dati sono cambiati');

    await user.click(screen.getByRole('button', { name: /Ricarica dati/ }));
    expect(onReload).toHaveBeenCalledTimes(1);
  });
});
