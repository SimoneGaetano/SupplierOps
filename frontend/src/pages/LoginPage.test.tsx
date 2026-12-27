import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useState } from 'react';
import { MemoryRouter, Route, RouterProvider, Routes, createMemoryRouter } from 'react-router-dom';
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
    updateCurrentUser: vi.fn(),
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
            updateCurrentUser: vi.fn(),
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

  it('ha la colonna di marca, l’illustrazione decorativa e nessuna registrazione', () => {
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

  it('mostra la conferma del cambio password e la toglie dallo stato della navigazione', async () => {
    const router = createMemoryRouter([{ path: '/login', element: <LoginPage /> }], {
      initialEntries: [{ pathname: '/login', state: { notice: 'password-changed' } }],
    });
    render(
      <AuthContext.Provider
        value={{
          status: 'anonymous',
          user: null,
          login: vi.fn(),
          logout: vi.fn(),
          updateCurrentUser: vi.fn(),
        }}
      >
        <RouterProvider router={router} />
      </AuthContext.Provider>,
    );

    expect(await screen.findByText('Password aggiornata')).toBeInTheDocument();
    expect(
      screen.getByText(
        'La nuova password è attiva e tutte le sessioni sono state chiuse: accedi di nuovo.',
      ),
    ).toBeInTheDocument();
    // L'avviso vive solo nello stato della navigazione: viene tolto subito, quindi ricaricando
    // la pagina non ricompare.
    await waitFor(() => expect(router.state.location.state).toBeNull());
  });

  it('senza un cambio password non mostra avvisi appesi', () => {
    renderLogin();

    expect(screen.queryByText('Password aggiornata')).not.toBeInTheDocument();
  });

  it('l’occhietto mostra la password digitata senza perderla', async () => {
    const user = userEvent.setup();
    renderLogin();

    const password = screen.getByLabelText('Password');
    await user.type(password, 'Demo-Password-2026!');
    expect(password).toHaveAttribute('type', 'password');

    await user.click(screen.getByRole('button', { name: 'Mostra password' }));

    expect(screen.getByLabelText('Password')).toHaveAttribute('type', 'text');
    expect(screen.getByLabelText('Password')).toHaveValue('Demo-Password-2026!');
    expect(screen.getByRole('button', { name: 'Nascondi password' })).toBeInTheDocument();
  });
});
