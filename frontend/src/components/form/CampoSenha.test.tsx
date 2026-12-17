import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { CampoSenha } from './CampoSenha';

function renderFormulario() {
  const aoEnviar = vi.fn((evento: React.FormEvent) => evento.preventDefault());
  render(
    <form onSubmit={aoEnviar}>
      <CampoSenha rotulo="Senha" autoComplete="current-password" />
      <CampoSenha rotulo="Confirmar senha" />
    </form>,
  );
  return { aoEnviar };
}

describe('CampoSenha', () => {
  it('começa oculto e mantém o autoComplete', () => {
    renderFormulario();

    expect(screen.getByLabelText('Senha')).toHaveAttribute('type', 'password');
    expect(screen.getByLabelText('Senha')).toHaveAttribute('autocomplete', 'current-password');
  });

  it('alterna mostrar e ocultar sem perder o texto nem enviar o formulário', async () => {
    const { aoEnviar } = renderFormulario();
    const campo = screen.getByLabelText('Senha');
    await userEvent.type(campo, 'segredo-123');

    await userEvent.click(screen.getAllByRole('button', { name: 'Mostrar senha' })[0]);

    expect(campo).toHaveAttribute('type', 'text');
    expect(campo).toHaveValue('segredo-123');
    expect(screen.getAllByRole('button', { name: 'Ocultar senha' })).toHaveLength(1);

    await userEvent.click(screen.getByRole('button', { name: 'Ocultar senha' }));

    expect(campo).toHaveAttribute('type', 'password');
    expect(campo).toHaveValue('segredo-123');
    expect(aoEnviar).not.toHaveBeenCalled();
  });

  it('cada campo alterna sozinho', async () => {
    renderFormulario();

    await userEvent.click(screen.getAllByRole('button', { name: 'Mostrar senha' })[1]);

    expect(screen.getByLabelText('Senha')).toHaveAttribute('type', 'password');
    expect(screen.getByLabelText('Confirmar senha')).toHaveAttribute('type', 'text');
  });

  it('o botão funciona pelo teclado', async () => {
    renderFormulario();
    const botao = screen.getAllByRole('button', { name: 'Mostrar senha' })[0];

    botao.focus();
    await userEvent.keyboard('{Enter}');

    expect(screen.getByLabelText('Senha')).toHaveAttribute('type', 'text');
    expect(botao).toHaveAttribute('aria-pressed', 'true');
  });
});
