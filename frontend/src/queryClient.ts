import { QueryClient } from '@tanstack/react-query';

/**
 * Client di TanStack Query unico per l'applicazione.
 *
 * Nessun retry automatico: un 401 viene già ritentato una volta dal client HTTP dopo il refresh, e
 * un errore dell'API (403, 404, 400) deve arrivare subito all'utente con il suo `ProblemDetail`.
 */
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: false,
      refetchOnWindowFocus: false,
      staleTime: 30_000,
    },
  },
});
