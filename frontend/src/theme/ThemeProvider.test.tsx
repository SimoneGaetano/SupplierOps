import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';

import { ThemeSwitcher } from '../components/ui/ThemeSwitcher';
import { ThemeProvider } from './ThemeProvider';
import { THEME_STORAGE_KEY } from './theme';

// Il tasto del tema salva la scelta nelle preferenze dell'utente: qui la chiamata è finta.
vi.mock('../api/endpoints', () => ({
  updatePreferences: vi.fn().mockImplementation(async (patch: unknown) => ({
    theme: 'SYSTEM',
    sidebarCollapsed: false,
    defaultPageSize: 10,
    ...(patch as object),
  })),
}));

interface MediaStub {
  dispatch: (matches: boolean) => void;
}

/** Sostituisce `window.matchMedia` con una versione controllabile dal test. */
function stubPrefersDark(initial: boolean): MediaStub {
  const listeners = new Set<(event: MediaQueryListEvent) => void>();
  const list = {
    matches: initial,
    media: '(prefers-color-scheme: dark)',
    addEventListener: (_type: string, listener: (event: MediaQueryListEvent) => void) => {
      listeners.add(listener);
    },
    removeEventListener: (_type: string, listener: (event: MediaQueryListEvent) => void) => {
      listeners.delete(listener);
    },
  };
  vi.stubGlobal('matchMedia', vi.fn().mockReturnValue(list));
  return {
    dispatch: (matches: boolean) => {
      list.matches = matches;
      listeners.forEach((listener) => listener({ matches } as MediaQueryListEvent));
    },
  };
}

function renderSwitcher() {
  const client = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={client}>
      <ThemeProvider>
        <ThemeSwitcher />
      </ThemeProvider>
    </QueryClientProvider>,
  );
}

/** Unico tasto del tema: il nome accessibile dice lo stato attivo («Tema: Sistema»). */
function themeButton() {
  return screen.getByRole('button', { name: /^Tema: / });
}

describe('tema (ThemeProvider + ThemeSwitcher)', () => {
  afterEach(() => {
    window.localStorage.clear();
    document.documentElement.removeAttribute('data-theme');
    vi.unstubAllGlobals();
  });

  it('senza preferenza salvata segue il sistema («Sistema» attivo)', () => {
    stubPrefersDark(true);
    renderSwitcher();

    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
    expect(screen.getByRole('button', { name: 'Tema: Sistema' })).toBeInTheDocument();
    expect(screen.getAllByRole('button')).toHaveLength(1);
    expect(window.localStorage.getItem(THEME_STORAGE_KEY)).toBeNull();
  });

  it('un clic porta a chiaro, subito, e salva la preferenza in so-theme', async () => {
    stubPrefersDark(true);
    const user = userEvent.setup();
    renderSwitcher();

    await user.click(themeButton());

    expect(document.documentElement).toHaveAttribute('data-theme', 'light');
    expect(window.localStorage.getItem(THEME_STORAGE_KEY)).toBe('light');
    expect(screen.getByRole('button', { name: 'Tema: Chiaro' })).toBeInTheDocument();
  });

  it('lo stesso tasto gira chiaro → scuro → sistema', async () => {
    stubPrefersDark(false);
    const user = userEvent.setup();
    renderSwitcher();

    await user.click(themeButton());
    expect(screen.getByRole('button', { name: 'Tema: Chiaro' })).toBeInTheDocument();
    await user.click(themeButton());
    expect(screen.getByRole('button', { name: 'Tema: Scuro' })).toBeInTheDocument();
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
    await user.click(themeButton());
    expect(screen.getByRole('button', { name: 'Tema: Sistema' })).toBeInTheDocument();
    expect(window.localStorage.getItem(THEME_STORAGE_KEY)).toBe('system');
  });

  it('riparte dalla preferenza salvata (ricaricando la pagina resta scuro)', async () => {
    stubPrefersDark(false);
    const user = userEvent.setup();
    const first = renderSwitcher();
    await user.click(themeButton());
    await user.click(themeButton());
    expect(window.localStorage.getItem(THEME_STORAGE_KEY)).toBe('dark');
    first.unmount();
    document.documentElement.removeAttribute('data-theme');

    renderSwitcher();

    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');
    expect(screen.getByRole('button', { name: 'Tema: Scuro' })).toBeInTheDocument();
  });

  it('con «Sistema» segue i cambi di prefers-color-scheme mentre l’app è aperta', async () => {
    const media = stubPrefersDark(false);
    renderSwitcher();
    expect(document.documentElement).toHaveAttribute('data-theme', 'light');

    act(() => media.dispatch(true));
    expect(document.documentElement).toHaveAttribute('data-theme', 'dark');

    act(() => media.dispatch(false));
    expect(document.documentElement).toHaveAttribute('data-theme', 'light');
  });
});
