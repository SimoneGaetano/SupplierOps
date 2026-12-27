import { useEffect } from 'react';
import { useLocation } from 'react-router-dom';

import { PageHeader } from '../../components/ui/PageHeader';
import { PreferencesSection } from './PreferencesSection';
import { ProfileSection } from './ProfileSection';
import { SecuritySection } from './SecuritySection';

/**
 * «Account e impostazioni»: il posto unico per la propria area personale, raggiunto cliccando la
 * riga utente in fondo alla barra laterale — oppure dalla ricerca in alto, che porta anche a una
 * sezione precisa (`/settings#profilo`, `#aspetto`, `#sicurezza`).
 *
 * Tre sezioni, tutte su dati veri del server: il profilo (si cambia solo il nome), l'aspetto e le
 * preferenze (tema, barra laterale, righe per pagina — salvate per utente) e la sicurezza (cambio
 * password e sessioni attive). Nessun controllo finto: quello che c'è, funziona.
 */
export function SettingsPage() {
  const location = useLocation();
  const hash = location.hash.replace('#', '');

  // Il router non scorre da solo all'ancora: con `#sezione` nell'indirizzo si porta la sezione in
  // cima (sotto la barra in alto, grazie a `scroll-mt-24`).
  useEffect(() => {
    if (!hash) {
      return;
    }
    const target = document.getElementById(hash);
    if (target && typeof target.scrollIntoView === 'function') {
      target.scrollIntoView({ block: 'start' });
    }
  }, [hash]);

  return (
    <div className="space-y-8">
      <PageHeader
        title="Account e impostazioni"
        description="Il tuo profilo, l'aspetto dell'interfaccia, la password e le sessioni aperte."
      />
      <ProfileSection />
      <PreferencesSection />
      <SecuritySection />
    </div>
  );
}
