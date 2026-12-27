import { useEffect, useState } from 'react';
import { useForm } from 'react-hook-form';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';

import { useAuth } from '../auth/AuthContext';
import { Logo } from '../components/brand/Logo';
import { Alert } from '../components/ui/Alert';
import { Button } from '../components/ui/Button';
import { Field } from '../components/ui/Field';
import { IconInfo } from '../components/ui/icons';
import { Input } from '../components/ui/Input';
import { PasswordInput } from '../components/ui/PasswordInput';
import { ProblemAlert } from '../components/ui/ProblemAlert';

interface LoginForm {
  email: string;
  password: string;
}

/** Credenziali della demo pubblica (le stesse del README). */
const DEMO_CREDENTIALS = {
  email: 'buyer@demo.supplierops.example',
  password: 'Demo-Password-2026!',
};

/**
 * Accesso con le credenziali (quelle della demo sono nel README).
 *
 * La schermata ha un **tema suo, fisso**: la classe `login-theme` sul contenitore ridefinisce i
 * token (pannello grigio, campi bianchi, testo blu notte) e non guarda la preferenza chiaro/scuro/
 * sistema dell'app. Due colonne, come nel mockup: a sinistra il blu notte del marchio con il logo
 * a colori (cubo crema/rame, scritta bianca), titolo e sottotitolo animati a cascata e, sotto,
 * l'illustrazione animata del processo d'acquisto (SVG con animazioni CSS, niente script: si vede
 * tutta intera con `object-contain`, ancorata in alto e mai più alta di `100vh - 260px`, così
 * accorciando la finestra rimpicciolisce senza risalire); a destra il modulo, centrato nella
 * metà, con «Usa credenziali demo» (compila i campi e invia) e la riga del marchio. Nessuna
 * registrazione: gli utenti si creano dall'API o dal seeder.
 *
 * Dopo il login si torna alla pagina che si voleva aprire, se c'era; altrimenti alla panoramica.
 * Un errore dell'API (credenziali sbagliate, troppi tentativi, rete) si mostra con il suo
 * `ProblemDetail`: codice e messaggio, senza indovinare il motivo.
 */
export function LoginPage() {
  const { status, login } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const [error, setError] = useState<unknown>(null);
  const [pending, setPending] = useState(false);
  const {
    register,
    handleSubmit,
    setValue,
    formState: { errors, isSubmitting },
  } = useForm<LoginForm>({ defaultValues: { email: '', password: '' } });

  const state = location.state as { from?: string; notice?: string } | null;
  const from = state?.from;
  const passwordChanged = state?.notice === 'password-changed';
  const [notice, setNotice] = useState(passwordChanged);

  // L'avviso di conferma vive solo nello stato della navigazione: appena letto lo si toglie,
  // così ricaricando la pagina (o tornando qui più tardi) non resta appeso.
  useEffect(() => {
    if (passwordChanged) {
      setNotice(true);
      navigate(location.pathname, { replace: true, state: null });
    }
  }, [passwordChanged, navigate, location.pathname]);

  if (status === 'authenticated') {
    return <Navigate to={from && from !== '/login' ? from : '/'} replace />;
  }

  const tryLogin = async (email: string, password: string) => {
    setError(null);
    setPending(true);
    try {
      await login(email, password);
    } catch (caught) {
      setError(caught);
    } finally {
      setPending(false);
    }
  };

  const onSubmit = handleSubmit((values) => tryLogin(values.email.trim(), values.password));

  const onUseDemo = () => {
    setValue('email', DEMO_CREDENTIALS.email);
    setValue('password', DEMO_CREDENTIALS.password);
    void tryLogin(DEMO_CREDENTIALS.email, DEMO_CREDENTIALS.password);
  };

  const busy = pending || isSubmitting;

  return (
    <div className="login-theme flex min-h-screen flex-col bg-canvas desktop:min-w-[800px] desktop:flex-row">
      <div className="flex items-center justify-center px-6 pt-6 text-white desktop:hidden">
        <Logo wordmark="current" className="h-14 w-auto max-w-full" />
      </div>

      <aside className="hidden min-w-0 flex-1 flex-col bg-night text-white desktop:flex desktop:min-h-screen desktop:min-w-[440px]">
        <div className="flex max-w-[922px] items-center px-11 pt-9">
          <Logo wordmark="current" className="h-16 w-auto" />
        </div>

        <div className="max-w-[922px] px-11 pt-8">
          <p className="login-rise login-rise-1 login-title font-bold tracking-tight">
            Ogni fornitore, offerta e consegna al suo posto.
          </p>

          <span
            aria-hidden="true"
            className="login-draw mt-4 block h-[3px] w-24 rounded-full bg-primary"
          />
          <p className="login-rise login-rise-3 login-subtitle mt-4 text-white">
            Ordini, approvazioni e incidenti in un unico filo.
          </p>
        </div>

        <div className="flex min-h-0 max-w-[922px] flex-1 items-start justify-center overflow-hidden pt-6">
          <img
            src="/brand/supplierops-filo-animato.svg"
            alt=""
            loading="eager"
            className="h-auto max-w-full min-h-[250px] w-full rounded-none object-contain object-top desktop:max-h-[calc(100vh-260px)]"
          />
        </div>
      </aside>

      <main className="flex flex-1 items-start justify-center px-6 pt-4 pb-10 desktop:[flex:0_1_600px] desktop:min-w-[360px] desktop:items-center desktop:px-10 desktop:py-10">
        <div className="w-full max-w-xl">
          <h1 className="text-[1.75rem] leading-tight font-bold tracking-tight text-text desktop:text-3xl desktop:leading-9">
            Bentornato
          </h1>
          <p className="mt-2 text-sm text-text-muted">Accedi al tuo account aziendale.</p>

          {notice && (
            <Alert
              tone="success"
              icon={<IconInfo className="size-5" />}
              title="Password aggiornata"
              className="mt-6"
            >
              <p>
                La nuova password è attiva e tutte le sessioni sono state chiuse: accedi di nuovo.
              </p>
            </Alert>
          )}

          <form
            className={notice ? 'mt-5 space-y-5' : 'mt-8 space-y-5'}
            onSubmit={(event) => void onSubmit(event)}
            noValidate
          >
            <Field htmlFor="login-email" label="Email" error={errors.email?.message}>
              <Input
                id="login-email"
                type="email"
                autoComplete="username"
                className="login-input"
                aria-invalid={errors.email ? true : undefined}
                aria-describedby={errors.email ? 'login-email-error' : undefined}
                {...register('email', {
                  required: "L'email è obbligatoria",
                  pattern: {
                    value: /^[^\s@]+@[^\s@]+\.[^\s@]+$/,
                    message: "L'email non è valida",
                  },
                })}
              />
            </Field>

            <Field htmlFor="login-password" label="Password" error={errors.password?.message}>
              <PasswordInput
                id="login-password"
                autoComplete="current-password"
                className="login-input"
                toggleClassName="text-[#5a5a5a] hover:text-[#0b1220]"
                aria-invalid={errors.password ? true : undefined}
                aria-describedby={errors.password ? 'login-password-error' : undefined}
                {...register('password', { required: 'La password è obbligatoria' })}
              />
            </Field>

            {error !== null && <ProblemAlert error={error} title="Accesso non riuscito" />}

            <Button
              type="submit"
              variant="primary"
              className="w-full py-3 text-base font-semibold"
              disabled={busy}
            >
              {busy ? 'Accesso in corso…' : 'Accedi'}
            </Button>
          </form>

          <p className="mt-6 text-center text-sm text-text-muted">
            SupplierOps · Procurement Management
          </p>

          <button
            type="button"
            onClick={onUseDemo}
            disabled={busy}
            className="mt-6 flex w-full flex-col items-start gap-0.5 rounded-xl border border-border bg-surface px-4 py-3 text-left transition-colors hover:border-text/25 hover:bg-surface-muted disabled:opacity-60"
          >
            <span className="text-sm font-semibold text-text">Usa credenziali demo</span>
            <span className="text-xs break-words text-text-muted">
              Compila e invia l&apos;accesso con l&apos;utente di demo ({DEMO_CREDENTIALS.email}).
            </span>
          </button>
        </div>
      </main>
    </div>
  );
}
