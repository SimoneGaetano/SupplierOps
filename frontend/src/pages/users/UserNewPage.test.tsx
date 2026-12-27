import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { createUser } from '../../api/endpoints';
import { user } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { UserNewPage } from './UserNewPage';

vi.mock('../../api/endpoints', () => ({ createUser: vi.fn() }));

const createUserMock = vi.mocked(createUser);

function renderNewUser() {
  return renderScreen(<UserNewPage />, {
    path: '/users/new',
    route: '/users/new',
    roles: ['ADMIN'],
    extraRoutes: [{ path: '/users', element: <div>Elenco utenti</div> }],
  });
}

describe('UserNewPage', () => {
  beforeEach(() => {
    createUserMock.mockReset();
  });

  it('valida i campi obbligatori e la lunghezza della password', async () => {
    const userEventSetup = userEvent.setup();
    renderNewUser();

    await userEventSetup.click(screen.getByRole('button', { name: 'Crea utente' }));
    expect(await screen.findByText("L'email è obbligatoria")).toBeInTheDocument();
    expect(screen.getByText('Il nome è obbligatorio')).toBeInTheDocument();
    expect(screen.getByText('La password è obbligatoria')).toBeInTheDocument();
    expect(screen.getByText('Assegnare almeno un ruolo')).toBeInTheDocument();
    expect(createUserMock).not.toHaveBeenCalled();

    await userEventSetup.type(screen.getByLabelText('Email'), 'nuovo@demo.supplierops.example');
    await userEventSetup.type(screen.getByLabelText('Nome e cognome'), 'Nuovo Utente');
    await userEventSetup.type(screen.getByLabelText('Password iniziale'), 'corta');
    await userEventSetup.click(screen.getByRole('checkbox', { name: 'BUYER' }));
    await userEventSetup.click(screen.getByRole('button', { name: 'Crea utente' }));

    expect(
      await screen.findByText('La password deve contenere tra 12 e 128 caratteri'),
    ).toBeInTheDocument();
    expect(createUserMock).not.toHaveBeenCalled();
  });

  it('crea l’utente con i ruoli scelti e apre l’elenco', async () => {
    const userEventSetup = userEvent.setup();
    createUserMock.mockResolvedValue(user());
    renderNewUser();

    await userEventSetup.type(screen.getByLabelText('Email'), 'nuovo@demo.supplierops.example');
    await userEventSetup.type(screen.getByLabelText('Nome e cognome'), 'Nuovo Utente');
    await userEventSetup.type(screen.getByLabelText('Password iniziale'), 'Password-Sicura-2026');
    await userEventSetup.click(screen.getByRole('checkbox', { name: 'BUYER' }));
    await userEventSetup.click(screen.getByRole('button', { name: 'Crea utente' }));

    await waitFor(() =>
      expect(createUserMock).toHaveBeenCalledWith({
        email: 'nuovo@demo.supplierops.example',
        fullName: 'Nuovo Utente',
        password: 'Password-Sicura-2026',
        roles: ['BUYER'],
      }),
    );
    expect(await screen.findByText('Elenco utenti')).toBeInTheDocument();
  });

  it('l’email già usata si mostra col codice email_already_exists', async () => {
    const userEventSetup = userEvent.setup();
    createUserMock.mockRejectedValue(
      apiError(409, 'email_already_exists', 'Esiste già un utente con questa email'),
    );
    renderNewUser();

    await userEventSetup.type(screen.getByLabelText('Email'), 'buyer@demo.supplierops.example');
    await userEventSetup.type(screen.getByLabelText('Nome e cognome'), 'Doppione');
    await userEventSetup.type(screen.getByLabelText('Password iniziale'), 'Password-Sicura-2026');
    await userEventSetup.click(screen.getByRole('checkbox', { name: 'VIEWER' }));
    await userEventSetup.click(screen.getByRole('button', { name: 'Crea utente' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('email_already_exists');
  });
});
