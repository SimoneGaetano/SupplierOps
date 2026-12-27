import { useAuth } from './AuthContext';

/** Ruoli che scrivono nel dominio: VIEWER e ADMIN leggono soltanto. */
const WRITE_ROLES = ['PROCUREMENT_MANAGER', 'BUYER'];

/**
 * Permessi di interfaccia ricavati dai ruoli dell'utente autenticato.
 *
 * Sono un aiuto per mostrare o nascondere i pulsanti e le voci di navigazione, non una regola di
 * sicurezza: l'autorizzazione vera resta sul server, che rifiuta comunque la richiesta con il
 * proprio codice (`access_denied`, `self_approval_forbidden`, `self_deactivation_forbidden`, …) e
 * l'interfaccia lo mostra così com'è.
 * - `canWrite`: operazioni di procurement (RFQ, offerte, ordini, consegne, incidenti, anagrafiche);
 * - `isManager`: approvazione e rifiuto degli ordini;
 * - `isAdmin`: gestione utenti (elenco, creazione, ruoli, attivazione).
 */
export function usePermissions(): { canWrite: boolean; isManager: boolean; isAdmin: boolean } {
  const { user } = useAuth();
  const roles = user?.roles ?? [];
  return {
    canWrite: roles.some((role) => WRITE_ROLES.includes(role)),
    isManager: roles.includes('PROCUREMENT_MANAGER'),
    isAdmin: roles.includes('ADMIN'),
  };
}
