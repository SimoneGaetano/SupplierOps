import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';

import { PasswordInput } from './PasswordInput';

describe('PasswordInput', () => {
  it('parte nascosto e l’occhietto mostra e richiude la password', async () => {
    const user = userEvent.setup();
    render(
      <>
        <label htmlFor="password">Password</label>
        <PasswordInput id="password" defaultValue="segreta" />
      </>,
    );

    const input = screen.getByLabelText('Password');
    expect(input).toHaveAttribute('type', 'password');
    const show = screen.getByRole('button', { name: 'Mostra password' });
    expect(show).toHaveAttribute('aria-pressed', 'false');

    await user.click(show);

    expect(input).toHaveAttribute('type', 'text');
    expect(input).toHaveValue('segreta');
    const hide = screen.getByRole('button', { name: 'Nascondi password' });
    expect(hide).toHaveAttribute('aria-pressed', 'true');

    await user.click(hide);

    expect(input).toHaveAttribute('type', 'password');
    expect(input).toHaveValue('segreta');
  });
});
