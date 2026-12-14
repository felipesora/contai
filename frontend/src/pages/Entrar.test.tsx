import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import type { Usuario } from '@/api/auth';
import { ROTAS_AUTH } from '@/api/rotas';
import { backendFalso, erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

const pendente: Usuario = {
  id: '1',
  nome: 'Ana',
  email: 'ana@exemplo.com',
  papel: 'USUARIO',
  situacao: 'PENDENTE',
  senhaTemporaria: false,
  criadoEm: '2026-12-01T00:00:00Z',
};

afterEach(() => vi.restoreAllMocks());

async function preencherEEnviar(email: string, senha: string) {
  await userEvent.type(await screen.findByLabelText('E-mail'), email);
  await userEvent.type(screen.getByLabelText('Senha'), senha);
  await userEvent.click(screen.getByRole('button', { name: 'Entrar' }));
}

describe('Entrar', () => {
  it('valida os campos sem chamar o backend', async () => {
    const fetchMock = backendFalso({ [ROTAS_AUTH.me]: () => new Response(null, { status: 401 }) });
    renderComApp(<App />, { rota: '/login' });

    await userEvent.click(await screen.findByRole('button', { name: 'Entrar' }));

    expect(await screen.findByText('Informe um e-mail válido.')).toBeInTheDocument();
    expect(screen.getByText('Informe a senha.')).toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([url]) => url === ROTAS_AUTH.login)).toBe(false);
  });

  it('mostra a mensagem genérica quando a senha está errada', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: () => new Response(null, { status: 401 }),
      [ROTAS_AUTH.login]: () => erroJson(401, 'E-mail ou senha inválidos.'),
    });
    renderComApp(<App />, { rota: '/login' });

    await preencherEEnviar('ana@exemplo.com', 'senha-errada');

    expect(await screen.findByRole('alert')).toHaveTextContent('E-mail ou senha inválidos.');
  });

  it('mostra "Acesso bloqueado." quando o login responde 403', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: () => new Response(null, { status: 401 }),
      [ROTAS_AUTH.login]: () => erroJson(403, 'Acesso bloqueado.'),
    });
    renderComApp(<App />, { rota: '/login' });

    await preencherEEnviar('ana@exemplo.com', 'qualquer-senha');

    expect(await screen.findByRole('alert')).toHaveTextContent('Acesso bloqueado.');
  });

  it('depois do login leva para a tela da situação', async () => {
    let logado = false;
    backendFalso({
      [ROTAS_AUTH.me]: () =>
        logado ? Response.json(pendente) : new Response(null, { status: 401 }),
      [ROTAS_AUTH.login]: () => {
        logado = true;
        return new Response(null, { status: 204 });
      },
    });
    renderComApp(<App />, { rota: '/login' });

    await preencherEEnviar('ana@exemplo.com', 'senha-certa-123');

    expect(
      await screen.findByRole('heading', { name: 'Aguardando aprovação' }),
    ).toBeInTheDocument();
  });

  it('leva para o cadastro pelo link "Criar conta"', async () => {
    backendFalso({ [ROTAS_AUTH.me]: () => new Response(null, { status: 401 }) });
    renderComApp(<App />, { rota: '/login' });

    await userEvent.click(await screen.findByRole('link', { name: 'Criar conta' }));

    expect(screen.getByRole('heading', { name: 'Criar conta' })).toBeInTheDocument();
  });
});
