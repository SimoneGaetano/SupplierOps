import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';

import { ApiError } from '../api/client';
import { AuthContext, type AuthContextValue } from '../auth/AuthContext';
import { LoginPage } from './LoginPage';

function renderLogin(overrides: Partial<AuthContextValue> = {}) {
  const auth: AuthContextValue = {
    status: 'anonymous',
    user: null,
    login: vi.fn().mockResolvedValue(undefined),
    logout: vi.fn(),
    ...overrides,
  };
  const view = render(
    <AuthContext.Provider value={auth}>
      <MemoryRouter initialEntries={['/login']}>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/" element={<div>Panoramica</div>} />
        </Routes>
      </MemoryRouter>
    </AuthContext.Provider>,
  );
  return { auth, ...view };
}

describe('LoginPage', () => {
  it('invia email e password e porta alla pagina iniziale dopo il login', async () => {
    const user = userEvent.setup();
    const loginSpy = vi.fn().mockResolvedValue(undefined);

    // Piccolo contenitore con stato: quando il login riesce la sessione diventa autenticata.
    function Harness() {
      const [status, setStatus] = useState<AuthContextValue['status']>('anonymous');
      return (
        <AuthContext.Provider
          value={{
            status,
            user: null,
            login: async (email, password) => {
              await loginSpy(email, password);
              setStatus('authenticated');
            },
            logout: vi.fn(),
          }}
        >
          <MemoryRouter initialEntries={['/login']}>
            <Routes>
              <Route path="/login" element={<LoginPage />} />
              <Route path="/" element={<div>Panoramica</div>} />
            </Routes>
          </MemoryRouter>
        </AuthContext.Provider>
      );
    }

    render(<Harness />);

    await user.type(screen.getByLabelText('Email'), ' buyer@demo.supplierops.example ');
    await user.type(screen.getByLabelText('Password'), 'Demo-Password-2026!');
    await user.click(screen.getByRole('button', { name: 'Accedi' }));

    expect(loginSpy).toHaveBeenCalledWith('buyer@demo.supplierops.example', 'Demo-Password-2026!');
    expect(await screen.findByText('Panoramica')).toBeInTheDocument();
  });

  it('mostra errore e codice del ProblemDetail quando le credenziali non sono valide', async () => {
    const user = userEvent.setup();
    const login = vi
      .fn()
      .mockRejectedValue(new ApiError(401, 'invalid_credentials', 'Email o password non corrette'));

    renderLogin({ login });

    await user.type(screen.getByLabelText('Email'), 'buyer@demo.supplierops.example');
    await user.type(screen.getByLabelText('Password'), 'sbagliata');
    await user.click(screen.getByRole('button', { name: 'Accedi' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Email o password non corrette');
    expect(alert).toHaveTextContent('invalid_credentials');
    expect(screen.queryByText('Panoramica')).not.toBeInTheDocument();
  });

  it('non chiama il server se i campi sono vuoti', async () => {
    const user = userEvent.setup();
    const { auth } = renderLogin();

    await user.click(screen.getByRole('button', { name: 'Accedi' }));

    expect(await screen.findByText("L'email è obbligatoria")).toBeInTheDocument();
    expect(auth.login).not.toHaveBeenCalled();
  });

  it('«Usa credenziali demo» compila i campi e invia l’accesso', async () => {
    const user = userEvent.setup();
    const { auth } = renderLogin();

    await user.click(screen.getByRole('button', { name: /Usa credenziali demo/ }));

    expect(auth.login).toHaveBeenCalledWith(
      'buyer@demo.supplierops.example',
      'Demo-Password-2026!',
    );
    expect(screen.getByLabelText('Email')).toHaveValue('buyer@demo.supplierops.example');
    expect(screen.getByLabelText('Password')).toHaveValue('Demo-Password-2026!');
  });

  it('ha la colonna di marca, la cartolina decorativa e nessuna registrazione', () => {
    renderLogin();

    expect(
      screen.getByText('Ordini, approvazioni e incidenti in un unico filo.'),
    ).toBeInTheDocument();
    // L'illustrazione è decorativa: `alt` vuoto, quindi non ha testo alternativo; entra tutta
    // nella colonna (`object-contain`). Angoli e misure non sono fissati dal test.
    const postcard = document.querySelector('img[src="/brand/supplierops-filo-animato.svg"]');
    expect(postcard).not.toBeNull();
    expect(postcard?.getAttribute('alt')).toBe('');
    expect(postcard?.className).toContain('object-contain');
    expect(screen.queryByRole('link', { name: /registr/i })).not.toBeInTheDocument();
    expect(screen.queryByText(/registrati/i)).not.toBeInTheDocument();
  });
});
