import { useCallback, useMemo, useRef, useState, type ReactNode } from 'react';

import { uploadIntakeDocument } from '../api/endpoints';
import {
  IDLE_INTAKE_OPERATION,
  IntakeOperationContext,
  type IntakeOperationState,
} from './IntakeOperationContext';

/**
 * Fornisce lo stato globale dell'operazione di intake. L'`AbortController` serve solo a chiudere
 * la richiesta dal browser («Annulla attesa»): il workflow n8n e il backend possono completare
 * comunque il lavoro; l'idempotenza per impronta evita doppioni se lo stesso file viene ricaricato.
 */
export function IntakeOperationProvider({ children }: { children: ReactNode }) {
  const [state, setState] = useState<IntakeOperationState>(IDLE_INTAKE_OPERATION);
  const controllerRef = useRef<AbortController | null>(null);
  const operationRef = useRef(0);

  const startUpload = useCallback(async (file: File) => {
    if (controllerRef.current) {
      return;
    }
    const controller = new AbortController();
    const operation = operationRef.current + 1;
    operationRef.current = operation;
    controllerRef.current = controller;
    setState({
      status: 'processing',
      fileName: file.name,
      result: null,
      error: null,
      acknowledged: false,
    });
    try {
      const result = await uploadIntakeDocument(file, controller.signal);
      if (operationRef.current !== operation || controller.signal.aborted) {
        return;
      }
      setState({
        status: 'success',
        fileName: file.name,
        result,
        error: null,
        acknowledged: false,
      });
    } catch (error) {
      if (operationRef.current !== operation || controller.signal.aborted) {
        return;
      }
      setState({ status: 'error', fileName: file.name, result: null, error, acknowledged: false });
    } finally {
      if (operationRef.current === operation) {
        controllerRef.current = null;
      }
    }
  }, []);

  const cancelWait = useCallback(() => {
    const controller = controllerRef.current;
    controllerRef.current = null;
    operationRef.current += 1;
    controller?.abort();
    setState(IDLE_INTAKE_OPERATION);
  }, []);

  // L'esito resta visibile nella pagina, ma il pallino in barra laterale si spegne appena
  // l'utente entra in `/intake` (e non torna finché non c'è un nuovo invio).
  const acknowledge = useCallback(() => {
    setState((current) =>
      (current.status === 'success' || current.status === 'error') && !current.acknowledged
        ? { ...current, acknowledged: true }
        : current,
    );
  }, []);

  const value = useMemo(
    () => ({ ...state, startUpload, cancelWait, acknowledge }),
    [state, startUpload, cancelWait, acknowledge],
  );

  return (
    <IntakeOperationContext.Provider value={value}>{children}</IntakeOperationContext.Provider>
  );
}
