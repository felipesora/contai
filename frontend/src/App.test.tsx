import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from './App';
import type { Usuario } from '@/features/auth/api/auth';
import { ROTAS_AUTH } from '@/api/rotas';
import { renderComApp } from '@/test/renderComApp';

const aprovado: Usuario = {
  id: '1',
  nome: 'Ana',
  email: 'ana@exemplo.com',
  papel: 'USUARIO',
  situacao: 'APROVADO',
  senhaTemporaria: false,
  criadoEm: '2026-12-01T00:00:00Z',
};

function mockBackend(
  usuario: Usuario | null,
  health: () => Promise<Response> = async () => Response.json({ status: 'UP' }),
) {
  vi.spyOn(globalThis, 'fetch').mockImplementation(async (url) => {
    if (url === ROTAS_AUTH.me) {
      return usuario ? Response.json(usuario) : new Response(null, { status: 401 });
    }
    if (url === ROTAS_AUTH.refresh) return new Response(null, { status: 401 });
    return health();
  });
}

afterEach(() => vi.restoreAllMocks());

describe('App', () => {
  it('mostra "API ok" quando o health responde UP', async () => {
    mockBackend(aprovado);
    renderComApp(<App />);

    expect(await screen.findByText('API ok ✅ (v2)')).toBeInTheDocument();
  });

  it('mostra erro, sem quebrar, quando o health falha', async () => {
    mockBackend(aprovado, () => Promise.reject(new TypeError('Failed to fetch')));
    renderComApp(<App />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'API indisponível: Não foi possível conectar à API',
    );
  });

  it('navega entre as páginas pelo menu', async () => {
    mockBackend(aprovado);
    renderComApp(<App />);

    await userEvent.click(await screen.findByRole('link', { name: 'Contas' }));
    expect(await screen.findByRole('heading', { name: 'Contas' })).toBeInTheDocument();
  });

  it('mostra a página 404 em rota inexistente', async () => {
    mockBackend(aprovado);
    renderComApp(<App />, { rota: '/nao-existe' });

    expect(
      await screen.findByRole('heading', { name: 'Página não encontrada' }),
    ).toBeInTheDocument();
  });

  it('o seletor de mês avança e volta', async () => {
    mockBackend(aprovado);
    renderComApp(<App />);

    const rotulo = await screen.findByText(/ de \d{4}$/);
    const inicial = rotulo.textContent;
    await userEvent.click(screen.getByRole('button', { name: 'Próximo mês' }));
    expect(rotulo.textContent).not.toBe(inicial);
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    expect(rotulo.textContent).toBe(inicial);
  });
});

describe('guardas de rota', () => {
  it('sem sessão, leva para o login', async () => {
    mockBackend(null);
    renderComApp(<App />, { rota: '/contas' });

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument();
  });

  it('com sessão, tira o usuário do login', async () => {
    mockBackend(aprovado);
    renderComApp(<App />, { rota: '/login' });

    expect(await screen.findByRole('heading', { name: 'Dashboard' })).toBeInTheDocument();
  });

  it('pendente só vê a tela de espera', async () => {
    mockBackend({ ...aprovado, situacao: 'PENDENTE' });
    renderComApp(<App />, { rota: '/contas' });

    expect(
      await screen.findByRole('heading', { name: 'Aguardando aprovação' }),
    ).toBeInTheDocument();
  });

  it('recusado só vê a tela de recusa', async () => {
    mockBackend({ ...aprovado, situacao: 'RECUSADO' });
    renderComApp(<App />);

    expect(await screen.findByRole('heading', { name: 'Acesso recusado' })).toBeInTheDocument();
  });

  it('com senha temporária, só vê a troca de senha', async () => {
    mockBackend({ ...aprovado, papel: 'ADMIN', senhaTemporaria: true });
    renderComApp(<App />, { rota: '/admin' });

    expect(await screen.findByRole('heading', { name: 'Crie uma senha nova' })).toBeInTheDocument();
  });

  it('aprovado não fica numa tela de situação', async () => {
    mockBackend(aprovado);
    renderComApp(<App />, { rota: '/aguardando-aprovacao' });

    expect(await screen.findByRole('heading', { name: 'Dashboard' })).toBeInTheDocument();
  });

  it('a área do ADMIN responde 404 para quem não é ADMIN', async () => {
    mockBackend(aprovado);
    renderComApp(<App />, { rota: '/admin' });

    expect(
      await screen.findByRole('heading', { name: 'Página não encontrada' }),
    ).toBeInTheDocument();
  });

  it('o ADMIN acessa a área do ADMIN', async () => {
    mockBackend({ ...aprovado, papel: 'ADMIN' });
    renderComApp(<App />, { rota: '/admin' });

    expect(await screen.findByRole('heading', { name: 'Administração' })).toBeInTheDocument();
  });

  it('mostra erro com "Tentar de novo" quando não consegue verificar a sessão', async () => {
    vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('Failed to fetch'));
    renderComApp(<App />);

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível verificar sua sessão',
    );
    expect(screen.getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });
});

describe('cabeçalho do app', () => {
  it('mostra o nome do usuário e sai pelo botão "Sair"', async () => {
    let logado = true;
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (url) => {
      if (url === ROTAS_AUTH.me) {
        return logado ? Response.json(aprovado) : new Response(null, { status: 401 });
      }
      if (url === ROTAS_AUTH.refresh) return new Response(null, { status: 401 });
      if (url === ROTAS_AUTH.logout) {
        logado = false;
        return new Response(null, { status: 204 });
      }
      return Response.json({ status: 'UP' });
    });
    renderComApp(<App />);

    expect(await screen.findByText('Ana')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Sair' }));

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument();
  });
});
