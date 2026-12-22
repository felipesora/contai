import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_AUTH } from '@/api/rotas';
import { backendFalso, erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';
import { sessaoMutavel, usuarioFalso } from '@/test/usuarios';

afterEach(() => vi.restoreAllMocks());

const adminComSenhaTemporaria = usuarioFalso({ papel: 'ADMIN', senhaTemporaria: true });

async function preencherEEnviar(atual: string, nova: string, confirmacao = nova) {
  await userEvent.type(await screen.findByLabelText('Senha temporária'), atual);
  await userEvent.type(screen.getByLabelText('Nova senha'), nova);
  await userEvent.type(screen.getByLabelText('Confirmar nova senha'), confirmacao);
  await userEvent.click(screen.getByRole('button', { name: 'Salvar senha nova' }));
}

describe('TrocarSenha', () => {
  it('os três campos de senha têm placeholder e botão de mostrar', async () => {
    backendFalso({ [ROTAS_AUTH.me]: () => Response.json(adminComSenhaTemporaria) });
    renderComApp(<App />);

    expect(await screen.findByLabelText('Senha temporária')).toHaveAttribute(
      'placeholder',
      'Digite a senha temporária',
    );
    expect(screen.getByLabelText('Nova senha')).toHaveAttribute('placeholder', 'Crie uma senha');
    expect(screen.getByLabelText('Confirmar nova senha')).toHaveAttribute(
      'placeholder',
      'Repita a senha',
    );
    expect(screen.getAllByRole('button', { name: 'Mostrar senha' })).toHaveLength(3);
  });

  it('troca a senha e libera o app', async () => {
    const sessao = sessaoMutavel(adminComSenhaTemporaria);
    const fetchMock = backendFalso({
      [ROTAS_AUTH.me]: sessao.responder,
      [ROTAS_AUTH.trocarSenha]: () => {
        sessao.definir({ ...adminComSenhaTemporaria, senhaTemporaria: false });
        return new Response(null, { status: 204 });
      },
    });
    renderComApp(<App />);

    await preencherEEnviar('temporaria-123', 'minha-senha-nova');

    expect(await screen.findByRole('heading', { name: 'Painel' })).toBeInTheDocument();
    const corpo = fetchMock.mock.calls.find(([url]) => url === ROTAS_AUTH.trocarSenha)?.[1]?.body;
    expect(JSON.parse(String(corpo))).toEqual({
      senhaAtual: 'temporaria-123',
      novaSenha: 'minha-senha-nova',
    });
  });

  it('não aceita a nova senha igual à atual', async () => {
    backendFalso({ [ROTAS_AUTH.me]: () => Response.json(adminComSenhaTemporaria) });
    renderComApp(<App />);

    await preencherEEnviar('mesma-senha-123', 'mesma-senha-123');

    expect(
      await screen.findByText('A nova senha precisa ser diferente da atual.'),
    ).toBeInTheDocument();
  });

  it('mostra o erro do backend quando a senha temporária está errada', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: () => Response.json(adminComSenhaTemporaria),
      [ROTAS_AUTH.trocarSenha]: () => erroJson(422, 'A senha atual está incorreta.'),
    });
    renderComApp(<App />);

    await preencherEEnviar('errada-1234', 'minha-senha-nova');

    expect(await screen.findByRole('alert')).toHaveTextContent('A senha atual está incorreta.');
  });

  it('avisa quando o backend recusa a senha comum e mantém o que foi digitado', async () => {
    const mensagem = 'Essa senha é muito comum e fácil de adivinhar. Escolha outra.';
    backendFalso({
      [ROTAS_AUTH.me]: () => Response.json(adminComSenhaTemporaria),
      [ROTAS_AUTH.trocarSenha]: () => erroJson(422, mensagem),
    });
    renderComApp(<App />);

    await preencherEEnviar('temporaria-123', 'senha123');

    expect(await screen.findByRole('alert')).toHaveTextContent(mensagem);
    expect(screen.getByLabelText('Senha temporária')).toHaveValue('temporaria-123');
    expect(screen.getByLabelText('Nova senha')).toHaveValue('senha123');
  });
});
