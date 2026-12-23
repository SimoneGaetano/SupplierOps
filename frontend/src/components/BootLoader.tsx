import { useSlowPending } from '../lib/useSlowPending';

interface BootLoaderProps {
  /**
   * Dopo quanti millisecondi compare il messaggio «Sto svegliando il servizio…».
   * `null` per non mostrarlo mai (per esempio quando si sa che l'attesa è breve).
   */
  wakeMessageAfterMs?: number | null;
}

/**
 * Il loader di marca: il cubo che si compone — le tre facce che arrivano da fuori e si uniscono.
 *
 * È lo stesso disegno della splash scritta a mano in `index.html`, che a sua volta viene da
 * `docs/Design/loader.html`: qui serve dentro React, mentre si ricostruisce la sessione dal cookie
 * di refresh. Le animazioni (e il fotogramma fermo con `prefers-reduced-motion`) stanno nel blocco
 * di stile di `index.html`, così esiste una sola definizione del movimento; qui ci sono solo il
 * disegno (classi `.so-boot` e `.f/.t/.l/.r`) e il testo.
 *
 * Le facce sono i tre poligoni del cubo del marchio (cima, sinistra, destra) con i colori fissi
 * `cube-top`/`cube-left`/`cube-right`, su fondo blu notte: la schermata di avvio non segue il tema
 * dell'applicazione.
 *
 * Non c'è nessuna barra di progresso: il tempo di avvio del servizio non è conoscibile dal
 * browser, e una barra finta sarebbe una bugia. Il messaggio «Sto svegliando il servizio…»
 * compare solo se l'attesa supera i 2–3 secondi (sul piano gratuito dell'hosting succede al
 * primo accesso dopo una pausa).
 */
export function BootLoader({ wakeMessageAfterMs = 2500 }: BootLoaderProps) {
  const showWakeMessage = useSlowPending(wakeMessageAfterMs !== null, wakeMessageAfterMs ?? 0);

  return (
    <div className="flex flex-col items-center gap-4 text-center">
      <svg className="so-boot" viewBox="-8 -8 60 60" role="img" aria-label="Caricamento in corso">
        <polygon className="f t fill-cube-top" points="22,2 42,12 22,23 2,12" />
        <polygon className="f l fill-cube-left" points="2,12 22,23 22,42 2,31" />
        <polygon className="f r fill-cube-right" points="22,23 42,12 42,31 22,42" />
      </svg>
      <p role="status" className="max-w-[34ch] text-[15px]/[1.5] text-cream">
        <span className="sr-only">Caricamento…</span>
        {showWakeMessage && (
          <span>Sto svegliando il servizio: può richiedere fino a un minuto la prima volta</span>
        )}
      </p>
    </div>
  );
}
