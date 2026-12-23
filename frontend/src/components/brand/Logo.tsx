interface LogoProps {
  className?: string;
  /**
   * Colore della scritta: `auto` segue il testo del tema (`fill-text`: blu notte nel chiaro,
   * chiaro nello scuro); `current` eredita `currentColor` dal contenitore, per i fondi blu notte.
   */
  wordmark?: 'auto' | 'current';
}

/**
 * Il marchio di SupplierOps: cubo 2.5D e wordmark, in SVG inline.
 *
 * Il cubo usa **sempre i colori fissi del file di marca** (crema `#F9E9DF` in cima, rame `#A9471F`
 * e `#8F391A` di lato: token `cube-top`/`cube-left`/`cube-right`, che non cambiano col tema), come
 * nel file `supplierops-logo.svg`. La scritta invece prende il colore del testo del tema, oppure
 * `currentColor` con `wordmark="current"` quando sta su un fondo blu notte (login).
 *
 * Nessun font esterno (lo stack `system-ui` del `<text>`), nessuna richiesta di rete; il cubo è lo
 * stesso simbolo del monogramma della favicon.
 */
export function LogoMark({ className }: { className?: string }) {
  return (
    <svg viewBox="2 2 40 40" className={className} aria-hidden="true" focusable="false">
      <polygon points="22,2 42,12 22,23 2,12" className="fill-cube-top" />
      <polygon points="2,12 22,23 22,42 2,31" className="fill-cube-left" />
      <polygon points="22,23 42,12 42,31 22,42" className="fill-cube-right" />
    </svg>
  );
}

export function Logo({ className, wordmark = 'auto' }: LogoProps) {
  const currentWordmark = wordmark === 'current';
  return (
    <svg
      viewBox="0 0 240 48"
      role="img"
      aria-label="SupplierOps"
      className={className ?? 'h-8 w-auto'}
    >
      <g>
        <polygon points="22,2 42,12 22,23 2,12" className="fill-cube-top" />
        <polygon points="2,12 22,23 22,42 2,31" className="fill-cube-left" />
        <polygon points="22,23 42,12 42,31 22,42" className="fill-cube-right" />
      </g>
      <text
        x="54"
        y="33"
        className={currentWordmark ? 'font-sans' : 'fill-text font-sans'}
        fontSize={26}
        fontWeight={700}
        letterSpacing={-0.8}
        fill={currentWordmark ? 'currentColor' : undefined}
      >
        SupplierOps
      </text>
    </svg>
  );
}
