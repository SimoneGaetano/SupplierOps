import { useAuth } from './AuthContext';

/** Ruoli che scrivono nel dominio (D15): VIEWER e ADMIN leggono soltanto. */
const WRITE_ROLES = ['PROCUREMENT_MANAGER', 'BUYER'];

/**
 * Permessi di interfaccia ricavati dai ruoli dell'utente autenticato.
 *
 * Sono un aiuto per mostrare o nascondere i pulsanti, non una regola di sicurezza: l'autorizzazione
 * vera resta sul server, che rifiuta comunque la richiesta con il proprio codice (`access_denied`,
 * `self_approval_forbidden`, …) e l'interfaccia lo mostra così com'è.
 * - `canWrite`: operazioni di procurement (RFQ, offerte, invio, annullamento);
 * - `isManager`: approvazione e rifiuto degli ordini.
 */
export function usePermissions(): { canWrite: boolean; isManager: boolean } {
  const { user } = useAuth();
  const roles = user?.roles ?? [];
  return {
    canWrite: roles.some((role) => WRITE_ROLES.includes(role)),
    isManager: roles.includes('PROCUREMENT_MANAGER'),
  };
}
