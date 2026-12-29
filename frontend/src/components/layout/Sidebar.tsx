import { NavLink, useNavigate } from 'react-router-dom';

import { useAuth } from '../../auth/AuthContext';
import { usePermissions } from '../../auth/usePermissions';
import { useIntakeOperation } from '../../intake/IntakeOperationContext';
import { cx } from '../../lib/cx';
import { Logo, LogoMark } from '../brand/Logo';
import { Button } from '../ui/Button';
import {
  IconChart,
  IconClose,
  IconHome,
  IconIncidents,
  IconLogout,
  IconOrders,
  IconProducts,
  IconRfq,
  IconSuppliers,
  IconUpload,
  IconUsers,
} from '../ui/icons';

interface NavItem {
  to: string;
  label: string;
  Icon: (props: { className?: string }) => React.JSX.Element;
  end: boolean;
}

/**
 * Voci della navigazione, raggruppate per area: solo quelle che esistono.
 *
 * «Approvvigionamento» ha richieste di offerta, ordini e incidenti; le offerte e le consegne si
 * aprono dalla richiesta o dall'ordine (l'API non ha un elenco generale di consegne). Il gruppo
 * «Amministrazione» con gli utenti compare soltanto a chi ha il ruolo ADMIN: la regola vera resta
 * sul server, che risponde 403 agli altri.
 */
const NAV_GROUPS: { label: string; adminOnly?: boolean; items: NavItem[] }[] = [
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
      { to: '/incidents', label: 'Incidenti', Icon: IconIncidents, end: false },
      { to: '/intake', label: 'Intake da PDF', Icon: IconUpload, end: false },
    ],
  },
  {
    label: 'Amministrazione',
    adminOnly: true,
    items: [{ to: '/users', label: 'Utenti', Icon: IconUsers, end: false }],
  },
];

interface SidebarProps {
  /** Solo icone e iniziali: la barra si restringe a 64 px. */
  collapsed?: boolean;
  /** Pannello a scomparsa su schermo stretto: più largo, così nomi e righe respirano. */
  wide?: boolean;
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
 * Barra laterale: marchio, navigazione fra le aree, e in fondo la riga dell'utente (pallino con
 * le iniziali e nome) che apre «Account e impostazioni» (`/settings`) più l'uscita. Il selettore
 * del tema sta nella barra in alto a destra. Da `lg` in su è fissa (collassabile a sole icone e
 * alta quanto lo schermo: non scorre con la pagina); sotto, vive in un pannello a scomparsa aperto
 * dal pulsante del menu, più largo (`wide`) e con voci e testi più grandi.
 */
export function Sidebar({
  collapsed = false,
  wide = false,
  onNavigate,
  onClose,
  className,
}: SidebarProps) {
  const { user, logout } = useAuth();
  const { isAdmin } = usePermissions();
  const { status: intakeStatus, acknowledged: intakeAcknowledged } = useIntakeOperation();
  const navigate = useNavigate();
  const groups = NAV_GROUPS.filter((group) => !group.adminOnly || isAdmin);

  const onLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <aside
      className={cx(
        'flex shrink-0 flex-col border-r border-border bg-surface',
        collapsed ? 'w-16' : wide ? 'w-72' : 'w-60',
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
        {groups.map((group, groupIndex) => (
          <div
            key={group.label}
            className={cx('space-y-1', groupIndex > 0 && 'border-t border-border pt-3')}
          >
            {!collapsed ? (
              <p className="px-2 pb-1 text-xs font-semibold tracking-wide text-text-muted uppercase lg:text-[11px]">
                {group.label}
              </p>
            ) : (
              <span className="sr-only">{group.label}</span>
            )}
            {group.items.map(({ to, label, Icon, end }) => {
              const outcomeToSee =
                (intakeStatus === 'success' || intakeStatus === 'error') && !intakeAcknowledged;
              const intakeState =
                to === '/intake' && (intakeStatus === 'processing' || outcomeToSee)
                  ? intakeStatus
                  : undefined;
              const intakeEffect =
                intakeState === 'processing'
                  ? 'intake-running'
                  : intakeState === 'success'
                    ? 'intake-done'
                    : intakeState === 'error'
                      ? 'intake-error'
                      : undefined;
              return (
                <NavLink
                  key={to}
                  to={to}
                  end={end}
                  onClick={onNavigate}
                  title={collapsed ? label : undefined}
                  aria-busy={intakeState === 'processing' ? true : undefined}
                  className={({ isActive }) =>
                    cx(
                      'flex items-center gap-3 rounded-lg px-2 py-3 text-base transition-colors lg:py-2 lg:text-sm',
                      collapsed && 'justify-center',
                      isActive
                        ? 'bg-primary-soft font-semibold text-primary-ink'
                        : 'text-text-muted hover:bg-surface-muted hover:text-text',
                      intakeEffect,
                    )
                  }
                >
                  <Icon className="size-5 shrink-0" />
                  <span className={collapsed ? 'sr-only' : undefined}>{label}</span>
                  {to === '/intake' && intakeState === 'processing' && (
                    <>
                      <span
                        aria-hidden="true"
                        className="ml-auto size-2 shrink-0 animate-pulse rounded-full bg-[#e8895c] motion-reduce:animate-none"
                      />
                      <span className="sr-only">, elaborazione in corso</span>
                    </>
                  )}
                  {to === '/intake' && intakeState === 'success' && (
                    <span className="sr-only">, ultimo invio riuscito</span>
                  )}
                  {to === '/intake' && intakeState === 'error' && (
                    <span className="sr-only">, ultimo invio non riuscito</span>
                  )}
                </NavLink>
              );
            })}
          </div>
        ))}
      </nav>

      <div className="space-y-2 border-t border-border px-2 py-3">
        <NavLink
          to="/settings"
          onClick={onNavigate}
          aria-label={`Account e impostazioni — ${user?.fullName ?? 'profilo'}`}
          title="Account e impostazioni"
          className={({ isActive }) =>
            cx(
              'flex items-center gap-2 rounded-lg px-2 py-3 transition-colors lg:py-2',
              collapsed && 'justify-center',
              isActive
                ? 'bg-primary-soft font-semibold text-primary-ink'
                : 'text-text hover:bg-surface-muted',
            )
          }
        >
          <span
            aria-hidden="true"
            className="flex size-9 shrink-0 items-center justify-center rounded-full bg-surface-muted text-sm font-semibold text-text-muted lg:size-8 lg:text-xs"
          >
            {initials(user?.fullName)}
          </span>
          {!collapsed && (
            <span className="min-w-0">
              <span className="block truncate text-base font-medium text-text lg:text-sm">
                {user?.fullName}
              </span>
              <span className="block truncate text-sm text-text-muted lg:text-xs">
                {user?.roles.join(', ')}
              </span>
            </span>
          )}
        </NavLink>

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
