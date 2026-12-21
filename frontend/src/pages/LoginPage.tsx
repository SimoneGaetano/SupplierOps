import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Navigate, useLocation } from 'react-router-dom';

import { useAuth } from '../auth/AuthContext';
import { ProblemAlert } from '../components/ProblemAlert';

interface LoginForm {
  email: string;
  password: string;
}

/**
 * Accesso con le credenziali (quelle della demo sono nel README).
 *
 * Dopo il login si torna alla pagina che si voleva aprire, se c'era; altrimenti alla panoramica.
 * Un errore dell'API (credenziali sbagliate, troppi tentativi, rete) si mostra con il suo
 * `ProblemDetail`: codice e messaggio, senza indovinare il motivo.
 */
export function LoginPage() {
  const { status, login } = useAuth();
  const location = useLocation();
  const [error, setError] = useState<unknown>(null);
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginForm>({ defaultValues: { email: '', password: '' } });

  const from = (location.state as { from?: string } | null)?.from;
  if (status === 'authenticated') {
    return <Navigate to={from && from !== '/login' ? from : '/'} replace />;
  }

  const onSubmit = handleSubmit(async (values) => {
    setError(null);
    try {
      await login(values.email.trim(), values.password);
    } catch (caught) {
      setError(caught);
    }
  });

  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-100 px-4">
      <div className="w-full max-w-md rounded-xl border border-slate-200 bg-white p-8 shadow-sm">
        <h1 className="text-2xl font-bold tracking-tight text-slate-900">SupplierOps</h1>
        <p className="mt-1 text-sm text-slate-600">
          Accedi con le credenziali demo per consultare fornitori, prodotti e KPI.
        </p>

        <form className="mt-6 space-y-4" onSubmit={(event) => void onSubmit(event)} noValidate>
          <div>
            <label htmlFor="login-email" className="block text-sm font-medium text-slate-700">
              Email
            </label>
            <input
              id="login-email"
              type="email"
              autoComplete="username"
              className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm outline-none focus:border-sky-500 focus:ring-2 focus:ring-sky-200"
              {...register('email', {
                required: "L'email è obbligatoria",
                pattern: { value: /^[^\s@]+@[^\s@]+\.[^\s@]+$/, message: "L'email non è valida" },
              })}
            />
            {errors.email && <p className="mt-1 text-xs text-red-700">{errors.email.message}</p>}
          </div>

          <div>
            <label htmlFor="login-password" className="block text-sm font-medium text-slate-700">
              Password
            </label>
            <input
              id="login-password"
              type="password"
              autoComplete="current-password"
              className="mt-1 w-full rounded-md border border-slate-300 px-3 py-2 text-sm outline-none focus:border-sky-500 focus:ring-2 focus:ring-sky-200"
              {...register('password', { required: 'La password è obbligatoria' })}
            />
            {errors.password && (
              <p className="mt-1 text-xs text-red-700">{errors.password.message}</p>
            )}
          </div>

          {error !== null && <ProblemAlert error={error} />}

          <button
            type="submit"
            disabled={isSubmitting}
            className="w-full rounded-md bg-sky-700 px-4 py-2 text-sm font-semibold text-white hover:bg-sky-800 disabled:cursor-not-allowed disabled:opacity-60"
          >
            {isSubmitting ? 'Accesso in corso…' : 'Accedi'}
          </button>
        </form>
      </div>
    </div>
  );
}
