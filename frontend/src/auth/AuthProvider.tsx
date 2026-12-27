import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';

import { SESSION_EXPIRED_EVENT, loginWeb, logoutWeb, refreshAccessToken } from '../api/client';
import { fetchMe } from '../api/endpoints';
import type { UserResponse } from '../api/types';
import { AuthContext, type AuthStatus } from './AuthContext';

/**
 * Tiene lo stato della sessione del browser.
 *
 * All'avvio prova a ricostruire la sessione con il refresh token nel cookie `HttpOnly`: se il
 * refresh riesce carica il profilo da `/api/v1/auth/me`, altrimenti l'utente è anonimo. L'access
 * token non viene salvato da nessuna parte: vive solo in memoria nel client HTTP. Quando una
 * chiamata non riesce più a rinnovarlo, l'evento di sessione scaduta riporta l'interfaccia al login.
 */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [status, setStatus] = useState<AuthStatus>('loading');
  const [user, setUser] = useState<UserResponse | null>(null);

  const loadUser = useCallback(async () => {
    const me = await fetchMe();
    setUser(me);
    setStatus('authenticated');
  }, []);

  useEffect(() => {
    let cancelled = false;
    async function bootstrap() {
      try {
        await refreshAccessToken();
        if (cancelled) {
          return;
        }
        await loadUser();
      } catch {
        if (!cancelled) {
          setUser(null);
          setStatus('anonymous');
        }
      }
    }
    void bootstrap();
    return () => {
      cancelled = true;
    };
  }, [loadUser]);

  useEffect(() => {
    const onExpired = () => {
      setUser(null);
      setStatus('anonymous');
    };
    window.addEventListener(SESSION_EXPIRED_EVENT, onExpired);
    return () => window.removeEventListener(SESSION_EXPIRED_EVENT, onExpired);
  }, []);

  const login = useCallback(
    async (email: string, password: string) => {
      await loginWeb(email, password);
      await loadUser();
    },
    [loadUser],
  );

  const logout = useCallback(async () => {
    await logoutWeb();
    setUser(null);
    setStatus('anonymous');
  }, []);

  const updateCurrentUser = useCallback((next: UserResponse) => {
    setUser(next);
  }, []);

  const value = useMemo(
    () => ({ status, user, login, logout, updateCurrentUser }),
    [status, user, login, logout, updateCurrentUser],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
