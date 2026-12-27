import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { useLocation } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

import {
  changePassword,
  getPreferences,
  listSessions,
  revokeOtherSessions,
  revokeSession,
  updatePreferences,
  updateProfile,
} from '../../api/endpoints';
import type { SessionResponse, UserPreferencesResponse, UserResponse } from '../../api/types';
import { ThemeProvider } from '../../theme/ThemeProvider';
import { apiError, renderScreen, userWithRoles } from '../../test/helpers';
import { SettingsPage } from './SettingsPage';

vi.mock('../../api/endpoints', () => ({
  changePassword: vi.fn(),
  getPreferences: vi.fn(),
  listSessions: vi.fn(),
  revokeOtherSessions: vi.fn(),
  revokeSession: vi.fn(),
  updatePreferences: vi.fn(),
  updateProfile: vi.fn(),
}));

const changePasswordMock = vi.mocked(changePassword);
const getPreferencesMock = vi.mocked(getPreferences);
const listSessionsMock = vi.mocked(listSessions);
const revokeOtherSessionsMock = vi.mocked(revokeOtherSessions);
const revokeSessionMock = vi.mocked(revokeSession);
const updatePreferencesMock = vi.mocked(updatePreferences);
const updateProfileMock = vi.mocked(updateProfile);

const DEFAULT_PREFERENCES: UserPreferencesResponse = {
  theme: 'SYSTEM',
  sidebarCollapsed: false,
  defaultPageSize: 10,
};

function session(overrides: Partial<SessionResponse> = {}): SessionResponse {
  return {
    id: 'session-1',
    userAgent: 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0 Safari/537.36',
    createdAt: '2026-12-20T08:00:00Z',
    lastUsedAt: '2026-12-25T09:00:00Z',
    expiresAt: '2026-12-27T08:00:00Z',
    current: true,
    ...overrides,
  };
}

const OTHER_SESSION = session({
  id: 'session-2',
  userAgent: 'Mozilla/5.0 (X11; Linux x86_64; rv:121.0) Gecko/20100101 Firefox/121.0',
  current: false,
});

function LoginNoticeProbe() {
  const location = useLocation();
  const notice = (location.state as { notice?: string } | null)?.notice;
  return <div>Schermata di accesso — avviso: {notice ?? 'nessuno'}</div>;
}

function renderSettings(
  roles: string[] = ['BUYER'],
  onUpdateUser?: (user: UserResponse) => void,
  route = '/settings',
) {
  return renderScreen(
    <ThemeProvider>
      <SettingsPage />
    </ThemeProvider>,
    {
      path: '/settings',
      route,
      roles,
      onUpdateUser,
      extraRoutes: [{ path: '/login', element: <LoginNoticeProbe /> }],
    },
  );
}

describe('SettingsPage', () => {
  beforeEach(() => {
    changePasswordMock.mockReset();
    getPreferencesMock.mockReset().mockResolvedValue(DEFAULT_PREFERENCES);
    listSessionsMock.mockReset().mockResolvedValue([session(), OTHER_SESSION]);
    revokeOtherSessionsMock.mockReset().mockResolvedValue(undefined);
    revokeSessionMock.mockReset().mockResolvedValue(undefined);
    updatePreferencesMock
      .mockReset()
      .mockImplementation(async (patch) => ({ ...DEFAULT_PREFERENCES, ...patch }));
    updateProfileMock.mockReset();
  });

  afterEach(() => {
    window.localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
  });

  it('mostra il profilo in sola lettura, cambia il nome e aggiorna l’utente in sessione', async () => {
    const user = userEvent.setup();
    const updatedName = vi.fn();
    updateProfileMock.mockResolvedValue({
      ...userWithRoles(['BUYER']),
      fullName: 'Mario Bianchi',
    });
    renderSettings(['BUYER'], updatedName);

    expect(await screen.findByText('buyer@demo.supplierops.example')).toBeInTheDocument();
    expect(screen.getAllByText(/Acquirente/).length).toBeGreaterThan(0);
    expect(screen.getByText(/Puoi creare e modificare fornitori/)).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Gestione utenti' })).not.toBeInTheDocument();

    const input = screen.getByLabelText('Nome e cognome');
    await user.clear(input);
    await user.type(input, '  Mario Bianchi  ');
    // Ogni sezione ha il suo pulsante di salvataggio: questo è quello del profilo.
    const profile = screen.getByRole('region', { name: 'Profilo' });
    await user.click(within(profile).getByRole('button', { name: 'Salva modifiche' }));

    await waitFor(() =>
      expect(updateProfileMock).toHaveBeenCalledWith({ fullName: 'Mario Bianchi' }),
    );
    expect(updatedName).toHaveBeenCalledWith(
      expect.objectContaining({ fullName: 'Mario Bianchi' }),
    );
    expect(await screen.findByText('Nome aggiornato')).toBeInTheDocument();
  });

  it('l’amministratore vede il collegamento a «Gestione utenti»', async () => {
    renderSettings(['ADMIN']);

    expect(await screen.findByRole('link', { name: 'Gestione utenti' })).toHaveAttribute(
      'href',
      '/users',
    );
  });

  it('aspetto: si sceglie nel modulo e si salva tutto insieme con «Salva modifiche»', async () => {
    const user = userEvent.setup();
    renderSettings();

    expect(await screen.findByRole('radio', { name: 'Sistema' })).toBeChecked();
    const preferences = screen.getByRole('region', { name: 'Aspetto e interfaccia' });
    const save = within(preferences).getByRole('button', { name: 'Salva modifiche' });
    // Niente da salvare: il pulsante della sezione è spento.
    expect(save).toBeDisabled();

    await user.click(screen.getByRole('radio', { name: 'Scuro' }));
    await user.click(screen.getByRole('radio', { name: 'Compressa' }));
    await user.selectOptions(screen.getByLabelText('Righe per pagina di default'), '50');
    // Le scelte restano nel modulo finché non si preme «Salva modifiche».
    expect(updatePreferencesMock).not.toHaveBeenCalled();
    expect(window.localStorage.getItem('so-theme')).not.toBe('dark');
    expect(save).toBeEnabled();

    // «Annulla» riporta indietro i controlli, senza chiamate.
    await user.click(within(preferences).getByRole('button', { name: 'Annulla' }));
    expect(screen.getByRole('radio', { name: 'Sistema' })).toBeChecked();
    expect(screen.getByRole('radio', { name: 'Espansa' })).toBeChecked();
    expect(save).toBeDisabled();
    expect(updatePreferencesMock).not.toHaveBeenCalled();

    await user.click(screen.getByRole('radio', { name: 'Scuro' }));
    await user.click(screen.getByRole('radio', { name: 'Compressa' }));
    await user.selectOptions(screen.getByLabelText('Righe per pagina di default'), '50');
    await user.click(save);

    // Un solo PATCH con le tre preferenze, non tre chiamate separate.
    await waitFor(() => expect(updatePreferencesMock).toHaveBeenCalledTimes(1));
    expect(updatePreferencesMock).toHaveBeenCalledWith({
      theme: 'DARK',
      sidebarCollapsed: true,
      defaultPageSize: 50,
    });
    await waitFor(() => expect(window.localStorage.getItem('so-theme')).toBe('dark'));
    expect(window.localStorage.getItem('so-page-size')).toBe('50');
    await waitFor(() => expect(document.documentElement).toHaveAttribute('data-theme', 'dark'));
    expect(await screen.findByText('Preferenze salvate')).toBeInTheDocument();
    await waitFor(() => expect(save).toBeDisabled());
  });

  it('elenca le sessioni con «Questa sessione» e revoca un altro dispositivo dopo la conferma', async () => {
    const user = userEvent.setup();
    renderSettings();

    expect(await screen.findByText('Chrome su Windows')).toBeInTheDocument();
    expect(screen.getByText('Questa sessione')).toBeInTheDocument();
    expect(screen.getByText('Firefox su Linux')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Revoca sessione: Firefox su Linux' }));
    const dialog = screen.getByRole('dialog', { name: 'Revocare la sessione?' });
    expect(revokeSessionMock).not.toHaveBeenCalled();
    await user.click(within(dialog).getByRole('button', { name: 'Revoca sessione' }));

    await waitFor(() => expect(revokeSessionMock).toHaveBeenCalledWith('session-2'));
  });

  it('«Disconnetti tutti gli altri dispositivi» chiede conferma e chiama l’endpoint', async () => {
    const user = userEvent.setup();
    renderSettings();

    await user.click(
      await screen.findByRole('button', { name: 'Disconnetti tutti gli altri dispositivi' }),
    );
    const dialog = screen.getByRole('dialog', {
      name: 'Disconnettere tutti gli altri dispositivi?',
    });
    await user.click(within(dialog).getByRole('button', { name: 'Disconnetti gli altri' }));

    await waitFor(() => expect(revokeOtherSessionsMock).toHaveBeenCalledTimes(1));
  });

  it('la password attuale errata si mostra col codice invalid_current_password', async () => {
    const user = userEvent.setup();
    changePasswordMock.mockRejectedValue(
      apiError(400, 'invalid_current_password', 'La password attuale non è corretta'),
    );
    renderSettings();

    await user.type(await screen.findByLabelText('Password attuale'), 'Sbagliata-2026!');
    await user.type(screen.getByLabelText('Nuova password'), 'Nuova-Password-2026');
    await user.type(screen.getByLabelText('Ripeti la nuova password'), 'Nuova-Password-2026');
    await user.click(screen.getByRole('button', { name: 'Cambia password' }));

    // L'avviso del modulo password è a sua volta un `role="alert"`: si cerca il codice vero.
    expect(await screen.findByText('invalid_current_password')).toBeInTheDocument();
    expect(screen.getByText('La password attuale non è corretta')).toBeInTheDocument();
  });

  it('dopo il cambio password torna al login con l’avviso di conferma', async () => {
    const user = userEvent.setup();
    changePasswordMock.mockResolvedValue(undefined);
    renderSettings();

    await user.type(await screen.findByLabelText('Password attuale'), 'Demo-Password-2026!');
    await user.type(screen.getByLabelText('Nuova password'), 'Nuova-Password-2026');
    await user.type(screen.getByLabelText('Ripeti la nuova password'), 'Nuova-Password-2026');
    await user.click(screen.getByRole('button', { name: 'Cambia password' }));

    await waitFor(() =>
      expect(changePasswordMock).toHaveBeenCalledWith({
        currentPassword: 'Demo-Password-2026!',
        newPassword: 'Nuova-Password-2026',
      }),
    );
    expect(
      await screen.findByText('Schermata di accesso — avviso: password-changed'),
    ).toBeInTheDocument();
  });

  it('le sezioni hanno le ancore e un indirizzo con # porta la sezione in cima', async () => {
    const scrollIntoView = vi.fn();
    Object.defineProperty(Element.prototype, 'scrollIntoView', {
      value: scrollIntoView,
      configurable: true,
      writable: true,
    });

    renderSettings(['BUYER'], undefined, '/settings#sicurezza');

    expect(await screen.findByRole('heading', { name: 'Sicurezza' })).toBeInTheDocument();
    expect(document.getElementById('profilo')).not.toBeNull();
    expect(document.getElementById('aspetto')).not.toBeNull();
    expect(document.getElementById('sicurezza')).not.toBeNull();
    await waitFor(() => expect(scrollIntoView).toHaveBeenCalled());
  });
});
