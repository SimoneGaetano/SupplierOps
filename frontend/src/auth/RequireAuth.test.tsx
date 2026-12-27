import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';

import { AuthContext, type AuthContextValue } from './AuthContext';
import { RequireAuth } from './RequireAuth';

function authValue(overrides: Partial<AuthContextValue>): AuthContextValue {
  return {
    status: 'anonymous',
    user: null,
    login: vi.fn(),
    logout: vi.fn(),
    updateCurrentUser: vi.fn(),
    ...overrides,
  };
}

function renderProtected(auth: AuthContextValue) {
  return render(
    <AuthContext.Provider value={auth}>
      <MemoryRouter initialEntries={['/suppliers']}>
        <Routes>
          <Route path="/login" element={<div>Schermata di accesso</div>} />
          <Route
            path="/suppliers"
            element={
              <RequireAuth>
                <div>Area protetta</div>
              </RequireAuth>
            }
          />
        </Routes>
      </MemoryRouter>
    </AuthContext.Provider>,
  );
}

describe('RequireAuth', () => {
  it('senza sessione porta al login invece di mostrare la pagina', () => {
    renderProtected(authValue({ status: 'anonymous' }));

    expect(screen.getByText('Schermata di accesso')).toBeInTheDocument();
    expect(screen.queryByText('Area protetta')).not.toBeInTheDocument();
  });

  it('con sessione autenticata mostra la pagina richiesta', () => {
    renderProtected(authValue({ status: 'authenticated' }));

    expect(screen.getByText('Area protetta')).toBeInTheDocument();
    expect(screen.queryByText('Schermata di accesso')).not.toBeInTheDocument();
  });

  it('mentre la sessione si ricostruisce non decide nulla', () => {
    renderProtected(authValue({ status: 'loading' }));

    expect(screen.getByRole('status')).toHaveTextContent('Caricamento');
    expect(screen.queryByText('Schermata di accesso')).not.toBeInTheDocument();
    expect(screen.queryByText('Area protetta')).not.toBeInTheDocument();
  });
});
