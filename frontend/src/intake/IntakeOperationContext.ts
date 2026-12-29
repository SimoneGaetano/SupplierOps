import { createContext, useContext } from 'react';

import type { IntakeBridgeOfferResponse } from '../api/types';

export type IntakeOperationStatus = 'idle' | 'processing' | 'success' | 'error';

export interface IntakeOperationState {
  status: IntakeOperationStatus;
  fileName: string | null;
  result: IntakeBridgeOfferResponse | null;
  error: unknown;
  /** L'esito (successo o errore) è già stato visto nella sezione `/intake`: il pallino sparisce. */
  acknowledged: boolean;
}

export interface IntakeOperationContextValue extends IntakeOperationState {
  startUpload: (file: File) => Promise<void>;
  cancelWait: () => void;
  acknowledge: () => void;
}

export const IDLE_INTAKE_OPERATION: IntakeOperationState = {
  status: 'idle',
  fileName: null,
  result: null,
  error: null,
  acknowledged: true,
};

/**
 * Stato dell'invio di un PDF a `/intake`, vivo sopra il router: cambiando pagina l'operazione
 * continua in background e al ritorno la pagina ritrova attesa, esito o errore. Senza provider
 * (per esempio un componente isolato in un test) il contesto parte già inattivo: nessun crash.
 */
export const IntakeOperationContext = createContext<IntakeOperationContextValue>({
  ...IDLE_INTAKE_OPERATION,
  startUpload: () => Promise.resolve(),
  cancelWait: () => {},
  acknowledge: () => {},
});

export function useIntakeOperation(): IntakeOperationContextValue {
  return useContext(IntakeOperationContext);
}
