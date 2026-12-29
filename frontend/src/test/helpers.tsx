import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import type { ReactElement } from 'react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { vi } from 'vitest';

import { ApiError } from '../api/client';
import type { ApiFieldError, UserResponse } from '../api/types';
import { AuthContext, type AuthContextValue } from '../auth/AuthContext';
import { IntakeOperationProvider } from '../intake/IntakeOperationProvider';

/** Utente di prova con i ruoli indicati (predefinito: BUYER). */
export function userWithRoles(roles: string[]): UserResponse {
  return {
    id: 'u1',
    email: 'buyer@demo.supplierops.example',
    fullName: 'Mario Rossi',
    active: true,
    roles,
    createdAt: '2026-01-01T00:00:00Z',
  };
}

/** ProblemDetail di prova: codice vero, messaggio, eventuali errori di campo. */
export function apiError(
  status: number,
  code: string,
  detail: string,
  errors?: ApiFieldError[],
): ApiError {
  return new ApiError(status, code, detail, errors);
}

interface ExtraRoute {
  path: string;
  element: ReactElement;
}

interface RenderScreenOptions {
  /** Indirizzo iniziale (predefinito: `/`). */
  route?: string;
  /** Percorso della rotta che mostra `element` (predefinito: qualsiasi, `*`). */
  path?: string;
  roles?: string[];
  /** Altre rotte necessarie per verificare una navigazione (per esempio il dettaglio dopo la creazione). */
  extraRoutes?: ExtraRoute[];
  /** Chiamata quando la schermata aggiorna l'utente in sessione (per esempio dopo il cambio nome). */
  onUpdateUser?: (user: UserResponse) => void;
}

/**
 * Monta una schermata con i provider veri (TanStack Query, sessione, router in memoria).
 * I ruoli della sessione si passano da qui: i test verificano cosa vede BUYER, PM, VIEWER e ADMIN.
 */
export function renderScreen(element: ReactElement, options: RenderScreenOptions = {}) {
  const { route = '/', path = '*', roles = ['BUYER'], extraRoutes = [], onUpdateUser } = options;
  const client = new QueryClient({
    defaultOptions: { queries: { retry: false, gcTime: 0 }, mutations: { retry: false } },
  });
  const auth: AuthContextValue = {
    status: 'authenticated',
    user: userWithRoles(roles),
    login: vi.fn(),
    logout: vi.fn().mockResolvedValue(undefined),
    updateCurrentUser: onUpdateUser ?? vi.fn(),
  };
  return render(
    <QueryClientProvider client={client}>
      <AuthContext.Provider value={auth}>
        <IntakeOperationProvider>
          <MemoryRouter initialEntries={[route]}>
            <Routes>
              <Route path={path} element={element} />
              {extraRoutes.map((extra) => (
                <Route key={extra.path} path={extra.path} element={extra.element} />
              ))}
            </Routes>
          </MemoryRouter>
        </IntakeOperationProvider>
      </AuthContext.Provider>
    </QueryClientProvider>,
  );
}
