import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_AUTH } from '@/api/rotas';
import { backendFalso, erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';
import { usuarioFalso } from '@/test/usuarios';

afterEach(() => vi.restoreAllMocks());

const ana = usuarioFalso();

function backend(trocar: () => Response = () => Response.json(ana)) {
  return backendFalso({
    [ROTAS_AUTH.me]: () => Response.json(ana),
    [ROTAS_AUTH.trocarSenha]: trocar,
  });
}

async function preencherEEnviar(atual: string, nova: string, confirmacao = nova) {
  if (atual) await userEvent.type(await screen.findByLabelText('Senha atual'), atual);
  await userEvent.type(screen.getByLabelText('Nova senha'), nova);
  await userEvent.type(screen.getByLabelText('Confirmar nova senha'), confirmacao);
  await userEvent.click(screen.getByRole('button', { name: 'Salvar senha nova' }));
}

const abrir = () => {
  renderComApp(<App />, { rota: '/alterar-senha' });
  return screen.findByRole('heading', { name: 'Alterar senha' });
};

describe('AlterarSenha', () => {
  it('o menu do usuário leva para a tela, que avisa sobre os outros aparelhos', async () => {
    backend();
    renderComApp(<App />);

    // Saiu do menu lateral: fica no menu do nome, junto de "Sair"
    const menu = await screen.findByRole('navigation', { name: 'Menu principal' });
    expect(within(menu).queryByRole('link', { name: 'Alterar senha' })).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: /^Menu de / }));
    await userEvent.click(screen.getByRole('link', { name: 'Alterar senha' }));

    expect(await screen.findByRole('heading', { name: 'Alterar senha' })).toBeInTheDocument();
    expect(screen.getByText(/outros aparelhos conectados precisarão entrar de novo/)).toBeVisible();
    expect(screen.getByLabelText('Senha atual')).toHaveAttribute(
      'placeholder',
      'Digite sua senha atual',
    );
  });

  it('troca a senha, mostra sucesso e continua logado na mesma tela', async () => {
    const fetchMock = backend();
    await abrir();

    await preencherEEnviar('senha-antiga-123', 'minha-senha-nova');

    expect(await within(screen.getByRole('main')).findByRole('status')).toHaveTextContent(
      'Senha alterada.',
    );
    expect(screen.getByRole('heading', { name: 'Alterar senha' })).toBeInTheDocument();
    expect(screen.getByLabelText('Senha atual')).toHaveValue('');
    const corpo = fetchMock.mock.calls.find(([url]) => url === ROTAS_AUTH.trocarSenha)?.[1]?.body;
    expect(JSON.parse(String(corpo))).toEqual({
      senhaAtual: 'senha-antiga-123',
      novaSenha: 'minha-senha-nova',
    });
  });

  it('pede a senha atual com a mensagem certa', async () => {
    backend();
    await abrir();

    await preencherEEnviar('', 'minha-senha-nova');

    expect(await screen.findByText('Informe a senha atual.')).toBeInTheDocument();
  });

  it('mostra o erro de senha atual incorreta', async () => {
    backend(() => erroJson(422, 'A senha atual está incorreta.'));
    await abrir();

    await preencherEEnviar('errada-1234', 'minha-senha-nova');

    expect(await screen.findByRole('alert')).toHaveTextContent('A senha atual está incorreta.');
    expect(within(screen.getByRole('main')).queryByRole('status')).not.toBeInTheDocument();
  });

  it('mostra o erro de muitas tentativas', async () => {
    backend(() => erroJson(422, 'Muitas tentativas erradas. Tente novamente em alguns minutos.'));
    await abrir();

    await preencherEEnviar('errada-1234', 'minha-senha-nova');

    expect(await screen.findByRole('alert')).toHaveTextContent('Muitas tentativas erradas.');
  });

  it('quem tem senha temporária continua preso na troca obrigatória', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: () => Response.json(usuarioFalso({ senhaTemporaria: true })),
    });
    renderComApp(<App />, { rota: '/alterar-senha' });

    expect(await screen.findByRole('heading', { name: 'Crie uma senha nova' })).toBeInTheDocument();
    expect(screen.getByLabelText('Senha temporária')).toBeInTheDocument();
    expect(screen.queryByRole('navigation', { name: 'Menu principal' })).not.toBeInTheDocument();
  });
});
