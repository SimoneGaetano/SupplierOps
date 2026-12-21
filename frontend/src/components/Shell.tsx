import { NavLink, Outlet, useNavigate } from 'react-router-dom';

import { useAuth } from '../auth/AuthContext';
import { SearchBar } from './SearchBar';

const navLinkClass = ({ isActive }: { isActive: boolean }) =>
  `rounded-md px-2 py-1 text-sm font-medium ${
    isActive ? 'bg-sky-100 text-sky-800' : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
  }`;

/**
 * Struttura comune delle schermate autenticate: intestazione con navigazione, ricerca globale,
 * utente con i ruoli e uscita. Le pagine compaiono nel riquadro centrale tramite `<Outlet />`.
 */
export function Shell() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const onLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-4 px-4 py-3">
          <NavLink to="/" className="text-lg font-bold tracking-tight text-slate-900">
            SupplierOps
          </NavLink>
          <nav aria-label="Navigazione principale" className="flex flex-wrap gap-1">
            <NavLink to="/suppliers" className={navLinkClass}>
              Fornitori
            </NavLink>
            <NavLink to="/products" className={navLinkClass}>
              Prodotti
            </NavLink>
            <NavLink to="/reports" className={navLinkClass}>
              KPI
            </NavLink>
          </nav>
          <div className="min-w-64 flex-1">
            <SearchBar />
          </div>
          <div className="flex items-center gap-3 text-sm">
            <div className="text-right">
              <p className="font-medium text-slate-800">{user?.fullName}</p>
              <p className="text-xs text-slate-500">{user?.roles.join(', ')}</p>
            </div>
            <button
              type="button"
              onClick={() => void onLogout()}
              className="rounded-md border border-slate-300 bg-white px-3 py-1.5 font-medium text-slate-700 hover:bg-slate-50"
            >
              Esci
            </button>
          </div>
        </div>
      </header>
      <main className="mx-auto max-w-6xl px-4 py-6">
        <Outlet />
      </main>
    </div>
  );
}
