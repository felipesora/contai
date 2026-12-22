import { screen, within } from '@testing-library/react';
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

function mockBackend(usuario: Usuario | null) {
  vi.spyOn(globalThis, 'fetch').mockImplementation(async (url) => {
    if (url === ROTAS_AUTH.me) {
      return usuario ? Response.json(usuario) : new Response(null, { status: 401 });
    }
    if (url === ROTAS_AUTH.refresh) return new Response(null, { status: 401 });
    return new Response(null, { status: 404 });
  });
}

afterEach(() => vi.restoreAllMocks());

describe('App', () => {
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
    // "Dezembro de 2026", e não "Dezembro De 2026"
    expect(rotulo).toHaveClass('first-letter:uppercase');
    expect(rotulo).not.toHaveClass('capitalize');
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

    expect(await screen.findByRole('heading', { name: 'Painel' })).toBeInTheDocument();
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

    expect(await screen.findByRole('heading', { name: 'Painel' })).toBeInTheDocument();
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
  it('o menu do usuário abre com o foco em "Configurações" e fecha com Esc', async () => {
    mockBackend(aprovado);
    renderComApp(<App />);

    const menu = await screen.findByRole('button', { name: 'Menu de Ana' });
    await userEvent.click(menu);
    expect(menu).toHaveAttribute('aria-expanded', 'true');
    // O menu lateral também tem o link: aqui é o do painel que abriu
    const painel = document.getElementById(menu.getAttribute('aria-controls')!)!;
    expect(within(painel).getByRole('link', { name: 'Configurações' })).toHaveFocus();

    await userEvent.keyboard('{Escape}');
    expect(painel).not.toBeInTheDocument();
    expect(menu).toHaveFocus();
  });

  // O extrato (/contas/:id) também tem; o teste dele está no ExtratoConta.test.tsx
  it.each(['/', '/lancamentos', '/recorrencias', '/categorias'])(
    'mostra o seletor de mês em %s, onde o mês muda o que aparece',
    async (rota) => {
      mockBackend(aprovado);
      renderComApp(<App />, { rota });
      expect(await screen.findByRole('button', { name: 'Próximo mês' })).toBeInTheDocument();
    },
  );

  it.each(['/contas/nova', '/contas/arquivadas', '/cartoes/novo', '/configuracoes'])(
    'esconde o seletor de mês em %s, onde ele não faria nada',
    async (rota) => {
      mockBackend(aprovado);
      renderComApp(<App />, { rota });
      await screen.findByRole('button', { name: 'Menu de Ana' });
      expect(screen.queryByRole('button', { name: 'Próximo mês' })).not.toBeInTheDocument();
    },
  );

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

    const menu = await screen.findByRole('button', { name: 'Menu de Ana' });
    expect(menu).toHaveTextContent('Ana');
    expect(menu).toHaveAttribute('aria-expanded', 'false');
    await userEvent.click(menu);
    await userEvent.click(screen.getByRole('button', { name: 'Sair' }));

    expect(await screen.findByRole('heading', { name: 'Entrar' })).toBeInTheDocument();
  });
});
