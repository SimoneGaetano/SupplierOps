import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';

import { listUsers, updateUser } from '../../api/endpoints';
import { pageOf, user } from '../../test/fixtures';
import { apiError, renderScreen } from '../../test/helpers';
import { UsersPage } from './UsersPage';

vi.mock('../../api/endpoints', () => ({
  listUsers: vi.fn(),
  updateUser: vi.fn(),
}));

const listUsersMock = vi.mocked(listUsers);
const updateUserMock = vi.mocked(updateUser);

function renderUsers(roles: string[] = ['ADMIN']) {
  return renderScreen(<UsersPage />, { path: '/users', route: '/users', roles });
}

describe('UsersPage', () => {
  beforeEach(() => {
    listUsersMock.mockReset();
    updateUserMock.mockReset();
  });

  it('l’amministratore vede elenco, ruoli, stato, «Nuovo utente» e «Modifica»', async () => {
    listUsersMock.mockResolvedValue(pageOf([user()]));
    renderUsers();

    expect(await screen.findByText('pm1@demo.supplierops.example')).toBeInTheDocument();
    expect(screen.getByText('Paola Manager')).toBeInTheDocument();
    expect(screen.getByText('PROCUREMENT_MANAGER')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Nuovo utente' })).toHaveAttribute(
      'href',
      '/users/new',
    );
    expect(
      screen.getByRole('button', { name: 'Modifica pm1@demo.supplierops.example' }),
    ).toBeInTheDocument();
    expect(listUsersMock).toHaveBeenCalledWith({
      page: 0,
      size: 10,
      sort: 'email,asc',
      q: undefined,
    });
  });

  it('un non amministratore non vede elenco né filtri e la pagina non chiama l’API', async () => {
    renderUsers(['BUYER']);

    expect(await screen.findByText('Riservato agli amministratori')).toBeInTheDocument();
    expect(screen.getByText(/403 access_denied/)).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Nuovo utente' })).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Cerca per email o nome')).not.toBeInTheDocument();
    expect(listUsersMock).not.toHaveBeenCalled();
  });

  it('il filtro q arriva all’API dopo la pausa di battitura', async () => {
    const userEventSetup = userEvent.setup();
    listUsersMock.mockResolvedValue(pageOf([user()]));
    renderUsers();

    await screen.findByText('Paola Manager');
    await userEventSetup.type(screen.getByLabelText('Cerca per email o nome'), 'paola');

    await waitFor(
      () => expect(listUsersMock).toHaveBeenLastCalledWith(expect.objectContaining({ q: 'paola' })),
      { timeout: 2000 },
    );
  });

  it('modifica ruoli e attivazione in una finestra; la disattivazione chiede conferma', async () => {
    const userEventSetup = userEvent.setup();
    listUsersMock.mockResolvedValue(pageOf([user()]));
    updateUserMock.mockResolvedValue(user({ roles: ['BUYER'], active: false }));
    renderUsers();

    await userEventSetup.click(
      await screen.findByRole('button', { name: 'Modifica pm1@demo.supplierops.example' }),
    );
    const dialog = screen.getByRole('dialog', { name: 'Modifica utente' });
    const rolesBox = within(dialog).getByRole('checkbox', { name: 'PROCUREMENT_MANAGER' });
    expect(rolesBox).toBeChecked();
    await userEventSetup.click(rolesBox);
    await userEventSetup.click(within(dialog).getByRole('checkbox', { name: 'BUYER' }));
    await userEventSetup.click(within(dialog).getByLabelText('Attivo'));
    await userEventSetup.click(within(dialog).getByRole('button', { name: 'Salva modifiche' }));

    // Disattivare toglie l'accesso: senza conferma non parte nessuna chiamata.
    expect(updateUserMock).not.toHaveBeenCalled();
    const confirm = screen.getByRole('dialog', { name: "Disattivare l'utente?" });
    await userEventSetup.click(within(confirm).getByRole('button', { name: 'Disattiva utente' }));

    await waitFor(() =>
      expect(updateUserMock).toHaveBeenCalledWith('u2', { roles: ['BUYER'], active: false }),
    );
    await waitFor(() =>
      expect(screen.queryByRole('dialog', { name: 'Modifica utente' })).not.toBeInTheDocument(),
    );
  });

  it('la finestra di modifica si chiude con Esc', async () => {
    const userEventSetup = userEvent.setup();
    listUsersMock.mockResolvedValue(pageOf([user()]));
    renderUsers();

    await userEventSetup.click(
      await screen.findByRole('button', { name: 'Modifica pm1@demo.supplierops.example' }),
    );
    expect(screen.getByRole('dialog', { name: 'Modifica utente' })).toBeInTheDocument();
    await userEventSetup.keyboard('{Escape}');
    expect(screen.queryByRole('dialog', { name: 'Modifica utente' })).not.toBeInTheDocument();
  });

  it('senza ruoli selezionati non chiama l’API e lo dice', async () => {
    const userEventSetup = userEvent.setup();
    listUsersMock.mockResolvedValue(pageOf([user({ roles: ['BUYER'] })]));
    renderUsers();

    await userEventSetup.click(
      await screen.findByRole('button', { name: 'Modifica pm1@demo.supplierops.example' }),
    );
    const dialog = screen.getByRole('dialog', { name: 'Modifica utente' });
    await userEventSetup.click(within(dialog).getByRole('checkbox', { name: 'BUYER' }));
    await userEventSetup.click(within(dialog).getByRole('button', { name: 'Salva modifiche' }));

    expect(await screen.findByText('Assegnare almeno un ruolo')).toBeInTheDocument();
    expect(updateUserMock).not.toHaveBeenCalled();
  });

  it('l’auto-disattivazione rifiutata dal server si mostra col codice vero', async () => {
    const userEventSetup = userEvent.setup();
    listUsersMock.mockResolvedValue(pageOf([user({ roles: ['ADMIN'] })]));
    updateUserMock.mockRejectedValue(
      apiError(409, 'self_deactivation_forbidden', 'Non puoi disattivare il tuo account'),
    );
    renderUsers();

    await userEventSetup.click(
      await screen.findByRole('button', { name: 'Modifica pm1@demo.supplierops.example' }),
    );
    const dialog = screen.getByRole('dialog', { name: 'Modifica utente' });
    await userEventSetup.click(within(dialog).getByLabelText('Attivo'));
    await userEventSetup.click(within(dialog).getByRole('button', { name: 'Salva modifiche' }));
    const confirm = screen.getByRole('dialog', { name: "Disattivare l'utente?" });
    await userEventSetup.click(within(confirm).getByRole('button', { name: 'Disattiva utente' }));

    const alert = await screen.findByRole('alert', {}, { timeout: 2000 });
    expect(alert).toHaveTextContent('self_deactivation_forbidden');
  });
});
