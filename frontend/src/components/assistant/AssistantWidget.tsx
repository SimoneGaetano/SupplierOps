import { useMutation, useQuery } from '@tanstack/react-query';
import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';

import { getAssistantStatus, sendAssistantMessage } from '../../api/endpoints';
import type {
  AssistantChatTurn,
  AssistantCitationResponse,
  AssistantCitationType,
} from '../../api/types';
import { Button } from '../ui/Button';
import { ProblemAlert } from '../ui/ProblemAlert';
import { IconClose, IconSend } from '../ui/icons';

/** Domande pronte mostrate all'apertura: un modo per capire cosa sa fare senza indovinare. */
const SUGGESTIONS = [
  'Che ordini sono in attesa di approvazione?',
  'Quali incidenti sono aperti?',
  'Confronta le offerte delle richieste in corso',
  'Perché non posso approvare un ordine che ho creato?',
];

/** Turni di cronologia rimandati al server: tre scambi, gli stessi che il server accetta. */
const MAX_HISTORY = 6;

/** Etichetta breve del tipo di documento citato: compare davanti al nome del record. */
const CITATION_LABEL: Record<AssistantCitationType, string> = {
  ORDER: 'Ordine',
  RFQ: 'Richiesta',
  OFFER: 'Offerta',
  SUPPLIER: 'Fornitore',
  PRODUCT: 'Prodotto',
  DELIVERY: 'Consegna',
  INCIDENT: 'Incidente',
  REPORT: 'KPI',
};

interface AssistantMessage {
  id: string;
  role: 'user' | 'assistant';
  text: string;
  citations: AssistantCitationResponse[];
}

/**
 * Assistente in sola lettura: il robottino tondo fisso in basso a destra e la sua finestrella.
 *
 * <p>Il bottone c'è sempre (è il robottino color rame, 60 px, con gli occhi che sbattono) e un
 * clic apre o chiude la finestrella sopra di sé; `aria-expanded` dice in che stato è. Il widget
 * vive dentro la struttura delle schermate autenticate (`AppShell`), quindi resta montato mentre si
 * cambia pagina: la conversazione appartiene alla sessione del browser e non viene salvata né in
 * `localStorage` né sul server. Si chiude con `Esc`, con la X o con un secondo clic sul robottino.</p>
 *
 * <p>Non è un doppione della ricerca `Ctrl/⌘K`: lo dice l'intestazione stessa. Quando il server
 * risponde `enabled: false` la finestrella resta raggiungibile ma spiega che l'assistente non è
 * configurato e non manda nulla; gli errori (`503`, `429`, `400`) sono mostrati con `ProblemAlert`,
 * quindi con il codice vero. Le citazioni sono collegamenti dell'applicazione (nessun ricaricamento)
 * e chiudono il pannello, perché chi clicca vuole vedere il documento.</p>
 */
export function AssistantWidget() {
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState<AssistantMessage[]>([]);
  const [draft, setDraft] = useState('');
  const [requestError, setRequestError] = useState<unknown>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const nextId = useRef(0);

  const status = useQuery({
    queryKey: ['assistant-status'],
    queryFn: getAssistantStatus,
    staleTime: 60_000,
    retry: false,
  });
  const enabled = status.data?.enabled === true;

  const mutation = useMutation({
    mutationFn: sendAssistantMessage,
    onSuccess: (response) => {
      setRequestError(null);
      setMessages((current) => [
        ...current,
        {
          id: `m${nextId.current++}`,
          role: 'assistant',
          text: response.answer,
          citations: response.citations,
        },
      ]);
    },
    onError: (error) => setRequestError(error),
  });

  // Esc chiude il pannello da qualunque punto abbia il fuoco, come la ricerca globale.
  useEffect(() => {
    if (!open) {
      return;
    }
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setOpen(false);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [open]);

  // Appena il pannello compare, il cursore va nella domanda: si può scrivere subito.
  useEffect(() => {
    if (open) {
      inputRef.current?.focus();
    }
  }, [open]);

  const pending = mutation.isPending;

  const ask = (text: string) => {
    const question = text.trim();
    if (!question || !enabled || pending) {
      return;
    }
    const history: AssistantChatTurn[] = messages
      .slice(-MAX_HISTORY)
      .map((message) => ({ role: message.role, content: message.text }));
    setRequestError(null);
    setDraft('');
    setMessages((current) => [
      ...current,
      { id: `m${nextId.current++}`, role: 'user', text: question, citations: [] },
    ]);
    mutation.mutate({ message: question, history: history.length > 0 ? history : undefined });
  };

  return (
    <>
      {open && (
        <section
          id="assistant-panel"
          role="dialog"
          aria-label="Assistente in sola lettura"
          className="assistant-pop"
        >
          <header className="flex items-start justify-between gap-2 border-b border-border px-4 py-3">
            <div>
              <p className="flex items-center gap-2 text-sm font-semibold text-text">
                Assistente SupplierOps
                <span className="rounded-full bg-primary-soft px-2 py-0.5 text-[10px] font-medium text-primary-ink">
                  Sola lettura
                </span>
              </p>
              <p className="mt-1 text-xs text-text-muted">
                Analisi e spiegazioni sui tuoi dati. Per cercare un record per testo usa Ctrl/⌘K.
              </p>
            </div>
            <button
              type="button"
              onClick={() => setOpen(false)}
              aria-label="Chiudi l'assistente"
              className="rounded-md p-1 text-text-muted hover:bg-surface-muted hover:text-text"
            >
              <IconClose className="size-4" />
            </button>
          </header>
          <div className="flex-1 space-y-3 overflow-y-auto px-4 py-3">
            {messages.length === 0 && (
              <div className="space-y-2">
                <p className="text-xs text-text-muted">Prova con una di queste domande:</p>
                <ul className="space-y-1">
                  {SUGGESTIONS.map((suggestion) => (
                    <li key={suggestion}>
                      <button
                        type="button"
                        onClick={() => ask(suggestion)}
                        disabled={!enabled || pending}
                        className="w-full rounded-lg border border-border bg-surface-muted px-3 py-2 text-left text-xs text-text hover:border-primary disabled:cursor-not-allowed disabled:opacity-60"
                      >
                        {suggestion}
                      </button>
                    </li>
                  ))}
                </ul>
              </div>
            )}
            {messages.map((message) => (
              <Bubble key={message.id} message={message} onNavigate={() => setOpen(false)} />
            ))}
            {pending && (
              <p className="text-xs text-text-muted">L&apos;assistente sta leggendo i dati…</p>
            )}
            {requestError != null && (
              <ProblemAlert error={requestError} title="L'assistente non ha risposto" />
            )}
          </div>
          {status.data && !enabled && (
            <p className="mx-4 mb-2 rounded-lg border border-dashed border-border bg-surface-muted px-3 py-2 text-xs text-text-muted">
              Assistente non configurato su questo ambiente: nessun modello collegato, quindi
              nessuna domanda viene inviata.
            </p>
          )}
          <form
            onSubmit={(event) => {
              event.preventDefault();
              ask(draft);
            }}
            className="border-t border-border px-4 py-3"
          >
            <label htmlFor="assistant-question" className="sr-only">
              Domanda per l&apos;assistente
            </label>
            <div className="flex items-end gap-2">
              <textarea
                id="assistant-question"
                ref={inputRef}
                rows={2}
                maxLength={1000}
                value={draft}
                onChange={(event) => setDraft(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === 'Enter' && !event.shiftKey) {
                    event.preventDefault();
                    ask(draft);
                  }
                }}
                disabled={!enabled || pending}
                placeholder={
                  enabled ? 'Chiedi qualcosa sui tuoi dati…' : 'Assistente non configurato'
                }
                className="w-full resize-none rounded-lg border border-border bg-surface px-3 py-2 text-sm text-text placeholder:text-text-muted disabled:cursor-not-allowed disabled:opacity-60"
              />
              <Button
                type="submit"
                variant="primary"
                size="sm"
                aria-label="Invia la domanda"
                disabled={!enabled || pending || draft.trim().length === 0}
              >
                <IconSend className="size-4" />
              </Button>
            </div>
          </form>
        </section>
      )}
      <button
        type="button"
        onClick={() => setOpen((current) => !current)}
        aria-expanded={open}
        aria-controls="assistant-panel"
        aria-label="Apri l'assistente in sola lettura"
        className="assistant-btn"
      >
        <BotFace />
      </button>
    </>
  );
}

/**
 * Il robottino del bottone: cerchio color rame con la faccia color crema, i due occhi che sbattono
 * ogni quattro secondi e il sorriso. È ridisegnato inline con i colori fissi del marchio (come il
 * cubo del logo): nessuna richiesta di rete, nessuna dipendenza, stessa grafica in ogni tema.
 */
function BotFace() {
  return (
    <svg width="60" height="60" aria-hidden="true" focusable="false" viewBox="0 0 64 64">
      <circle cx="32" cy="32" r="32" className="fill-cube-left" />
      <path d="M32 13v7" className="stroke-cube-top" strokeWidth="3" strokeLinecap="round" />
      <circle cx="32" cy="12" r="3.5" className="fill-cube-top" />
      <rect x="14" y="20" width="36" height="28" rx="10" className="fill-cube-top" />
      <rect x="9" y="29" width="4" height="10" rx="2" className="fill-cube-top" />
      <rect x="51" y="29" width="4" height="10" rx="2" className="fill-cube-top" />
      <g className="assistant-eyes">
        <circle cx="24.5" cy="32" r="3.5" fill="#2c2c2c" />
        <circle cx="39.5" cy="32" r="3.5" fill="#2c2c2c" />
      </g>
      <path
        d="M25 40q7 4 14 0"
        fill="none"
        stroke="#2c2c2c"
        strokeWidth="2.5"
        strokeLinecap="round"
      />
    </svg>
  );
}

interface BubbleProps {
  message: AssistantMessage;
  onNavigate: () => void;
}

/** Un turno del dialogo: domanda a destra, risposta con le citazioni a sinistra. */
function Bubble({ message, onNavigate }: BubbleProps) {
  if (message.role === 'user') {
    return (
      <p className="ml-auto w-fit max-w-[85%] rounded-lg rounded-br-sm bg-primary px-3 py-2 text-xs text-on-primary">
        {message.text}
      </p>
    );
  }
  return (
    <div className="max-w-[95%] space-y-2 rounded-lg rounded-bl-sm bg-surface-muted px-3 py-2 text-xs text-text">
      <p className="whitespace-pre-line">{message.text}</p>
      {message.citations.length > 0 && (
        <ul className="flex flex-wrap gap-1.5" aria-label="Documenti citati">
          {message.citations.map((citation) => (
            <li key={citation.id}>
              <Link
                to={citation.href}
                onClick={onNavigate}
                className="inline-flex items-center gap-1 rounded-full border border-border bg-surface px-2 py-0.5 text-[11px] text-primary-ink hover:border-primary"
              >
                {CITATION_LABEL[citation.type]}: {citation.label}
              </Link>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
