import type { UserRole } from '../api/types';

/**
 * Nomi leggibili dei ruoli e sintesi dei permessi reali, per la pagina «Account e impostazioni».
 *
 * I ruoli sono quelli assegnati dall'amministratore; le azioni consentite sono le stesse che
 * l'interfaccia mostra o nasconde con `usePermissions` (e che il server applica comunque).
 */

const ROLE_LABELS: Record<UserRole, string> = {
  ADMIN: 'Amministratore',
  PROCUREMENT_MANAGER: 'Responsabile acquisti',
  BUYER: 'Acquirente',
  VIEWER: 'Sola lettura',
};

/** Nome leggibile di un ruolo; un valore sconosciuto si mostra così com'è. */
export function describeRole(role: string): string {
  return ROLE_LABELS[role as UserRole] ?? role;
}

/** Nomi leggibili dei ruoli, separati da virgola. */
export function describeRoles(roles: string[]): string {
  return roles.map(describeRole).join(', ');
}

interface Permissions {
  canWrite: boolean;
  isManager: boolean;
  isAdmin: boolean;
}

/** Frasi brevi su ciò che il ruolo permette davvero di fare nell'applicazione. */
export function permissionSummary({ canWrite, isManager, isAdmin }: Permissions): string[] {
  const lines: string[] = [];
  if (canWrite) {
    lines.push(
      'Puoi creare e modificare fornitori, prodotti, richieste di offerta, offerte, ordini, consegne e incidenti.',
    );
  }
  if (isManager) {
    lines.push('Puoi approvare o rifiutare gli ordini di altri.');
  }
  if (isAdmin) {
    lines.push('Puoi creare utenti, assegnare ruoli e attivare o disattivare gli account.');
  }
  if (lines.length === 0) {
    lines.push('Puoi consultare i dati, senza azioni di scrittura.');
  }
  return lines;
}
