import { NavLink, useNavigate } from 'react-router-dom';

import { useAuth } from '../../auth/AuthContext';
import { cx } from '../../lib/cx';
import { Logo, LogoMark } from '../brand/Logo';
import { Button } from '../ui/Button';
import {
  IconChart,
  IconClose,
  IconHome,
  IconLogout,
  IconOrders,
  IconProducts,
  IconRfq,
  IconSuppliers,
} from '../ui/icons';

interface NavItem {
  to: string;
  label: string;
  Icon: (props: { className?: string }) => React.JSX.Element;
  end: boolean;
}

/**
 * Voci della navigazione, raggruppate per area: solo quelle che esistono in questa versione.
 *
 * Il gruppo «Approvvigionamento» ha richieste di offerta e ordini (le offerte si aprono dalla
 * richiesta o dall'elenco). Consegne, incidenti e utenti non compaiono finché non esistono le loro
 * pagine (M14.5): una voce che porta a «pagina non trovata» è peggio di una voce assente.
 */
const NAV_GROUPS: { label: string; items: NavItem[] }[] = [
  {
    label: 'Generale',
    items: [
      { to: '/', label: 'Panoramica', Icon: IconHome, end: true },
      { to: '/suppliers', label: 'Fornitori', Icon: IconSuppliers, end: false },
      { to: '/products', label: 'Prodotti', Icon: IconProducts, end: false },
      { to: '/reports', label: 'KPI fornitori', Icon: IconChart, end: false },
    ],
  },
  {
    label: 'Approvvigionamento',
    items: [
      { to: '/rfqs', label: 'Richieste di offerta', Icon: IconRfq, end: false },
      { to: '/orders', label: 'Ordini', Icon: IconOrders, end: false },
    ],
  },
];

interface SidebarProps {
  /** Solo icone e iniziali: la barra si restringe a 64 px. */
  collapsed?: boolean;
  /** Su schermo stretto la barra vive in un pannello a scomparsa: al clic si chiude. */
  onNavigate?: () => void;
  /** Chiude il pannello a scomparsa: mostra la X in alto, accanto al marchio. */
  onClose?: () => void;
  className?: string;
}

function initials(fullName: string | undefined): string {
  if (!fullName) {
    return '?';
  }
  return fullName
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase() ?? '')
    .join('');
}

/**
 * Barra laterale: marchio, navigazione fra le aree, e in fondo l'utente con i ruoli e l'uscita.
 * Il selettore del tema sta nella barra in alto a destra. Da `lg` in su è fissa (collassabile a
 * sole icone); sotto, vive in un pannello a scomparsa aperto dal pulsante del menu.
 */
export function Sidebar({ collapsed = false, onNavigate, onClose, className }: SidebarProps) {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const onLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <aside
      className={cx(
        'flex shrink-0 flex-col border-r border-border bg-surface',
        collapsed ? 'w-16' : 'w-60',
        className,
      )}
    >
      <div className={cx('flex items-center gap-2 px-3 py-4', collapsed && 'justify-center')}>
        <NavLink
          to="/"
          onClick={onNavigate}
          aria-label="SupplierOps — Panoramica"
          className="rounded-md"
        >
          {collapsed ? (
            <LogoMark className="size-7" />
          ) : (
            // Il cubo del marchio occupa 40/48 dell'altezza del SVG: con h = 2,1rem (33,6 px) il
            // cubo misura 28 px, esattamente come il monogramma a barra compressa (`size-7`).
            <Logo className="h-[2.1rem] w-auto" />
          )}
        </NavLink>
        {onClose && !collapsed && (
          <button
            type="button"
            onClick={onClose}
            aria-label="Chiudi il menu"
            title="Chiudi il menu"
            className="ml-auto rounded-lg border border-border bg-surface p-2 text-text-muted hover:bg-surface-muted hover:text-text"
          >
            <IconClose className="size-4" />
          </button>
        )}
      </div>

      <nav
        aria-label="Navigazione principale"
        className="flex-1 space-y-4 overflow-y-auto px-2 py-2"
      >
        {NAV_GROUPS.map((group, groupIndex) => (
          <div
            key={group.label}
            className={cx('space-y-1', groupIndex > 0 && 'border-t border-border pt-3')}
          >
            {!collapsed ? (
              <p className="px-2 pb-1 text-[11px] font-semibold tracking-wide text-text-muted uppercase">
                {group.label}
              </p>
            ) : (
              <span className="sr-only">{group.label}</span>
            )}
            {group.items.map(({ to, label, Icon, end }) => (
              <NavLink
                key={to}
                to={to}
                end={end}
                onClick={onNavigate}
                title={collapsed ? label : undefined}
                className={({ isActive }) =>
                  cx(
                    'flex items-center gap-3 rounded-lg px-2 py-2 text-sm transition-colors',
                    collapsed && 'justify-center',
                    isActive
                      ? 'bg-primary-soft font-semibold text-primary-ink'
                      : 'text-text-muted hover:bg-surface-muted hover:text-text',
                  )
                }
              >
                <Icon className="size-5 shrink-0" />
                <span className={collapsed ? 'sr-only' : undefined}>{label}</span>
              </NavLink>
            ))}
          </div>
        ))}
      </nav>

      <div className="space-y-3 border-t border-border px-2 py-3">
        <div className={cx('flex items-center gap-2', collapsed && 'justify-center')}>
          <span
            aria-hidden="true"
            className="flex size-8 shrink-0 items-center justify-center rounded-full bg-surface-muted text-xs font-semibold text-text-muted"
          >
            {initials(user?.fullName)}
          </span>
          {!collapsed && (
            <div className="min-w-0">
              <p className="truncate text-sm font-medium text-text">{user?.fullName}</p>
              <p className="truncate text-xs text-text-muted">{user?.roles.join(', ')}</p>
            </div>
          )}
          {collapsed && (
            <span className="sr-only">
              {user?.fullName} — {user?.roles.join(', ')}
            </span>
          )}
        </div>

        <Button
          variant="ghost"
          size="sm"
          className={cx('w-full', collapsed && 'px-0')}
          onClick={() => void onLogout()}
        >
          <IconLogout className="size-4" />
          <span className={collapsed ? 'sr-only' : undefined}>Esci</span>
        </Button>
      </div>
    </aside>
  );
}
