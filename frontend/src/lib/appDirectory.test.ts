import { describe, expect, it } from 'vitest';

import { searchAppDestinations } from './appDirectory';

describe('searchAppDestinations', () => {
  it('trova pagine e sezioni dell’app, anche con più parole e senza accenti', () => {
    const settings = searchAppDestinations('impostazioni', { isAdmin: false });
    expect(settings.map((entry) => entry.to)).toContain('/settings');

    const password = searchAppDestinations('cambio password', { isAdmin: false });
    expect(password.map((entry) => entry.label)).toEqual(['Cambio password']);
    expect(password[0].to).toBe('/settings#sicurezza');

    expect(searchAppDestinations('righe pagina', { isAdmin: false })[0].to).toBe(
      '/settings#aspetto',
    );
    // L'etichetta «Sé» non esiste: qui conta solo che gli accenti non impediscano il confronto.
    expect(searchAppDestinations('sessìoni', { isAdmin: false })[0].label).toBe('Sessioni attive');
    // La sezione locale dell'intake si trova anche cercando «pdf» o «caricare».
    expect(searchAppDestinations('intake', { isAdmin: false })[0].to).toBe('/intake');
    expect(searchAppDestinations('caricare pdf', { isAdmin: false })[0].label).toBe(
      'Intake da PDF',
    );
  });

  it('basta un carattere: il vuoto e i soli spazi non propongono nulla', () => {
    expect(searchAppDestinations('', { isAdmin: false })).toEqual([]);
    expect(searchAppDestinations('   ', { isAdmin: false })).toEqual([]);
    const oneLetter = searchAppDestinations(' p ', { isAdmin: false });
    expect(oneLetter.length).toBeGreaterThan(0);
    expect(oneLetter.map((entry) => entry.label)).toContain('Panoramica');
  });

  it('le voci degli amministratori esistono solo per un ADMIN', () => {
    expect(searchAppDestinations('utenti', { isAdmin: false }).map((e) => e.label)).not.toContain(
      'Utenti',
    );
    expect(searchAppDestinations('utenti', { isAdmin: true }).map((e) => e.label)).toContain(
      'Utenti',
    );
  });
});
