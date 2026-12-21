import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';

import { FullPageLoading } from '../components/FullPageLoading';
import { useAuth } from './AuthContext';

/**
 * Guardia delle rotte protette: senza sessione si torna al login, ricordando dove si voleva andare.
 *
 * Mentre la sessione si ricostruisce dal cookie non si decide nulla (si mostrerebbe un lampo di
 * login a ogni ricaricamento della pagina).
 */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { status } = useAuth();
  const location = useLocation();

  if (status === 'loading') {
    return <FullPageLoading />;
  }
  if (status === 'anonymous') {
    return (
      <Navigate to="/login" replace state={{ from: `${location.pathname}${location.search}` }} />
    );
  }
  return <>{children}</>;
}
