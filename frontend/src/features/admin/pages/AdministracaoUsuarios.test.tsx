import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_ADMIN, ROTAS_AUTH } from '@/api/rotas';
import type { UsuarioAdmin } from '@/features/admin/api/admin';
import type { Usuario } from '@/features/auth/api/auth';
import { backendFalso, erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';
import { usuarioAdminFalso, usuarioFalso } from '@/test/usuarios';

afterEach(() => vi.restoreAllMocks());

const admin = usuarioFalso({ id: 'admin-1', nome: 'Admin', papel: 'ADMIN' });
const bia = usuarioAdminFalso({
  id: 'u-2',
  nome: 'Bia',
  email: 'bia@exemplo.com',
  situacao: 'PENDENTE',
});

const listaPendentes = `${ROTAS_ADMIN.usuarios}?situacao=PENDENTE`;

/**
 * Backend com uma lista mutável de usuários: as ações mudam a situação de verdade. Quem vem sem
 * `loginTravado` (como o `admin`, que também é a resposta do /me) entra na lista destravado.
 */
function backendAdmin(usuarios: (Usuario | UsuarioAdmin)[]) {
  let lista: UsuarioAdmin[] = usuarios.map((u) => ({ loginTravado: false, ...u }));
  const mudarSituacao = (id: string, situacao: Usuario['situacao']) => () => {
    lista = lista.map((u) => (u.id === id ? { ...u, situacao } : u));
    return new Response(null, { status: 204 });
  };
  const filtrar = (situacao: Usuario['situacao']) => () =>
    Response.json(lista.filter((u) => u.situacao === situacao));

  return backendFalso({
    [ROTAS_AUTH.me]: () => Response.json(admin),
    [listaPendentes]: filtrar('PENDENTE'),
    [`${ROTAS_ADMIN.usuarios}?situacao=APROVADO`]: filtrar('APROVADO'),
    [`${ROTAS_ADMIN.usuarios}?situacao=BLOQUEADO`]: filtrar('BLOQUEADO'),
    [ROTAS_ADMIN.usuarios]: () => Response.json(lista),
    [ROTAS_ADMIN.acaoUsuario('u-2', 'aprovar')]: mudarSituacao('u-2', 'APROVADO'),
    [ROTAS_ADMIN.acaoUsuario('u-2', 'bloquear')]: mudarSituacao('u-2', 'BLOQUEADO'),
    [ROTAS_ADMIN.acaoUsuario('u-2', 'desbloquear')]: mudarSituacao('u-2', 'APROVADO'),
    [ROTAS_ADMIN.acaoUsuario('u-2', 'liberar-login')]: () => {
      lista = lista.map((u) => (u.id === 'u-2' ? { ...u, loginTravado: false } : u));
      return new Response(null, { status: 204 });
    },
    [ROTAS_ADMIN.acaoUsuario('u-2', 'promover')]: () => {
      lista = lista.map((u) => (u.id === 'u-2' ? { ...u, papel: 'ADMIN' } : u));
      return Response.json(lista.find((u) => u.id === 'u-2'));
    },
    [ROTAS_ADMIN.acaoUsuario('u-2', 'senha-temporaria')]: () => {
      lista = lista.map((u) => (u.id === 'u-2' ? { ...u, senhaTemporaria: true } : u));
      return Response.json({ senha: SENHA_GERADA });
    },
  });
}

const SENHA_GERADA = 'q7Zk-temporaria-gerada-pelo-backend';

/** Abre a confirmação de "Gerar senha temporária" da Bia (aprovada) e confirma. */
async function gerarSenhaDaBia() {
  await screen.findByText('Bia');
  await userEvent.click(
    within(cartaoDe('Bia')).getByRole('button', { name: 'Gerar senha temporária' }),
  );
  const confirmacao = screen.getByRole('dialog', { name: 'Gerar senha temporária' });
  expect(confirmacao).toHaveTextContent('a sessão aberta cai na hora');
  await userEvent.click(within(confirmacao).getByRole('button', { name: 'Gerar senha' }));
  return screen.findByRole('dialog', { name: 'Senha temporária de Bia' });
}

function mockClipboard(writeText: (texto: string) => Promise<void>) {
  const espiao = vi.fn(writeText);
  Object.defineProperty(navigator, 'clipboard', {
    value: { writeText: espiao },
    configurable: true,
  });
  return espiao;
}

function cartaoDe(nome: string) {
  return screen.getByRole('group', { name: `Ações para ${nome}` });
}

describe('AdministracaoUsuarios', () => {
  it('mostra os pendentes por padrão', async () => {
    backendAdmin([bia]);
    renderComApp(<App />, { rota: '/admin' });

    expect(await screen.findByText('Bia')).toBeInTheDocument();
    expect(screen.getByText('bia@exemplo.com')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Pendentes' })).toHaveAttribute(
      'aria-pressed',
      'true',
    );
  });

  it('aprovar pede confirmação antes e, confirmado, tira o cadastro da lista', async () => {
    const fetchMock = backendAdmin([bia]);
    renderComApp(<App />, { rota: '/admin' });

    await screen.findByText('Bia');
    await userEvent.click(within(cartaoDe('Bia')).getByRole('button', { name: 'Aprovar' }));

    const dialogo = screen.getByRole('dialog', { name: 'Aprovar cadastro' });
    expect(dialogo).toHaveTextContent('confirme com Bia, por fora do sistema');
    expect(fetchMock.mock.calls.some(([url]) => String(url).endsWith('/aprovar'))).toBe(false);

    await userEvent.click(within(dialogo).getByRole('button', { name: 'Já confirmei, aprovar' }));

    expect(await screen.findByText('Cadastro de Bia aprovado.')).toBeInTheDocument();
    expect(await screen.findByText('Nenhum cadastro esperando aprovação.')).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('cancelar a confirmação não executa a ação', async () => {
    const fetchMock = backendAdmin([bia]);
    renderComApp(<App />, { rota: '/admin' });

    await screen.findByText('Bia');
    await userEvent.click(within(cartaoDe('Bia')).getByRole('button', { name: 'Bloquear' }));
    await userEvent.click(screen.getByRole('button', { name: 'Cancelar' }));

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([url]) => String(url).endsWith('/bloquear'))).toBe(false);
  });

  it('desbloquear e destravar login acontecem sem confirmação', async () => {
    backendAdmin([{ ...bia, situacao: 'BLOQUEADO', loginTravado: true }]);
    renderComApp(<App />, { rota: '/admin?situacao=BLOQUEADO' });

    await screen.findByText('Bia');
    await userEvent.click(within(cartaoDe('Bia')).getByRole('button', { name: 'Destravar login' }));
    expect(await screen.findByText('Login de Bia destravado.')).toBeInTheDocument();

    await userEvent.click(within(cartaoDe('Bia')).getByRole('button', { name: 'Desbloquear' }));
    expect(await screen.findByText('Bia foi desbloqueado.')).toBeInTheDocument();
    expect(await screen.findByText('Nenhum usuário bloqueado.')).toBeInTheDocument();
  });

  describe('pesquisa por nome ou e-mail', () => {
    const joao = usuarioAdminFalso({
      id: 'u-4',
      nome: 'João Pereira',
      email: 'joao@exemplo.com',
      situacao: 'APROVADO',
    });

    it('filtra a lista da situação sem chamar o backend de novo', async () => {
      const fetchMock = backendAdmin([bia, { ...joao, situacao: 'PENDENTE' }]);
      renderComApp(<App />, { rota: '/admin' });
      await screen.findByText('Bia');
      const chamadasAntes = fetchMock.mock.calls.length;

      await userEvent.type(screen.getByLabelText('Pesquisar por nome ou e-mail'), ' JOAO ');

      expect(screen.getByText('João Pereira')).toBeInTheDocument();
      expect(screen.queryByText('Bia')).not.toBeInTheDocument();
      expect(fetchMock.mock.calls.length).toBe(chamadasAntes);
    });

    it('sem resultado em Pendentes oferece buscar em todos, mantendo o texto', async () => {
      const fetchMock = backendAdmin([bia, joao]);
      renderComApp(<App />, { rota: '/admin' });
      await screen.findByText('Bia');

      await userEvent.type(screen.getByLabelText('Pesquisar por nome ou e-mail'), 'joão');

      expect(screen.getByText('Nenhum usuário encontrado em Pendentes.')).toBeInTheDocument();
      await userEvent.click(screen.getByRole('button', { name: 'Buscar em todos' }));

      expect(await screen.findByText('João Pereira')).toBeInTheDocument();
      expect(screen.getByRole('button', { name: 'Todos' })).toHaveAttribute('aria-pressed', 'true');
      expect(screen.getByLabelText('Pesquisar por nome ou e-mail')).toHaveValue('joão');
      expect(screen.queryByText('Bia')).not.toBeInTheDocument();
      // O texto pode ser um e-mail: não vai para a URL nem para o backend
      expect(fetchMock.mock.calls.some(([url]) => /jo(a|ã|%C3%A3)o/i.test(String(url)))).toBe(
        false,
      );
    });

    it('em Todos, sem resultado, não oferece buscar em todos', async () => {
      backendAdmin([bia]);
      renderComApp(<App />, { rota: '/admin?situacao=TODOS' });
      await screen.findByText('Bia');

      await userEvent.type(screen.getByLabelText('Pesquisar por nome ou e-mail'), 'carlos');

      expect(screen.getByText('Nenhum usuário encontrado.')).toBeInTheDocument();
      expect(screen.queryByRole('button', { name: 'Buscar em todos' })).not.toBeInTheDocument();
    });
  });

  it('troca de filtro pela URL', async () => {
    backendAdmin([bia, usuarioFalso({ id: 'u-3', nome: 'Caio', situacao: 'APROVADO' })]);
    renderComApp(<App />, { rota: '/admin' });

    await screen.findByText('Bia');
    await userEvent.click(screen.getByRole('button', { name: 'Aprovados' }));

    expect(await screen.findByText('Caio')).toBeInTheDocument();
    expect(screen.queryByText('Bia')).not.toBeInTheDocument();
  });

  it('o ADMIN não vê nenhuma ação na própria linha enquanto o login não está travado', async () => {
    backendAdmin([admin]);
    renderComApp(<App />, { rota: '/admin?situacao=TODOS' });

    await screen.findByText('Admin', { selector: 'p' });
    expect(within(cartaoDe('Admin')).queryAllByRole('button')).toEqual([]);
  });

  it('login travado mostra o selo e "Destravar login", que somem depois de usado', async () => {
    backendAdmin([{ ...bia, situacao: 'APROVADO', loginTravado: true }]);
    renderComApp(<App />, { rota: '/admin?situacao=APROVADO' });

    await screen.findByText('Bia');
    const cartao = () => cartaoDe('Bia').closest('li')!;
    expect(within(cartao()).getByText('Login travado')).toBeInTheDocument();

    await userEvent.click(within(cartaoDe('Bia')).getByRole('button', { name: 'Destravar login' }));

    expect(await screen.findByText('Login de Bia destravado.')).toBeInTheDocument();
    await waitFor(() =>
      expect(within(cartao()).queryByText('Login travado')).not.toBeInTheDocument(),
    );
    expect(
      within(cartaoDe('Bia')).queryByRole('button', { name: 'Destravar login' }),
    ).not.toBeInTheDocument();
  });

  it('sem login travado não aparece o selo nem "Destravar login"', async () => {
    backendAdmin([bia]);
    renderComApp(<App />, { rota: '/admin' });

    await screen.findByText('Bia');
    expect(
      within(cartaoDe('Bia').closest('li')!).queryByText('Login travado'),
    ).not.toBeInTheDocument();
    expect(
      within(cartaoDe('Bia')).queryByRole('button', { name: 'Destravar login' }),
    ).not.toBeInTheDocument();
  });

  it('mostra o erro do backend dentro da confirmação', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: () => Response.json(admin),
      [listaPendentes]: () => Response.json([bia]),
      [ROTAS_ADMIN.acaoUsuario('u-2', 'recusar')]: () =>
        erroJson(422, 'Só é possível recusar um usuário pendente.'),
    });
    renderComApp(<App />, { rota: '/admin' });

    await screen.findByText('Bia');
    await userEvent.click(within(cartaoDe('Bia')).getByRole('button', { name: 'Recusar' }));
    const dialogo = screen.getByRole('dialog', { name: 'Recusar cadastro' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Recusar' }));

    expect(await within(dialogo).findByRole('alert')).toHaveTextContent(
      'Só é possível recusar um usuário pendente.',
    );
  });

  it('gera a senha temporária, mostra uma vez, copia e some ao fechar', async () => {
    backendAdmin([{ ...bia, situacao: 'APROVADO' }]);
    renderComApp(<App />, { rota: '/admin?situacao=APROVADO' });

    const dialogo = await gerarSenhaDaBia();
    expect(within(dialogo).getByLabelText('Senha temporária')).toHaveTextContent(SENHA_GERADA);
    expect(dialogo).toHaveTextContent('não será mostrada de novo');

    const writeText = mockClipboard(() => Promise.resolve());
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Copiar senha' }));
    expect(writeText).toHaveBeenCalledWith(SENHA_GERADA);
    expect(within(dialogo).getByRole('status')).toHaveTextContent('Senha copiada.');

    await userEvent.click(within(dialogo).getByRole('button', { name: 'Fechar' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(screen.queryByText(SENHA_GERADA)).not.toBeInTheDocument();
    expect(screen.getByText('Senha temporária de Bia gerada.')).toBeInTheDocument();
    // A lista é recarregada e o cartão passa a mostrar o selo
    expect(await screen.findByText('Senha temporária')).toBeInTheDocument();
  });

  it('se não conseguir copiar, pede para copiar manualmente', async () => {
    backendAdmin([{ ...bia, situacao: 'APROVADO' }]);
    renderComApp(<App />, { rota: '/admin?situacao=APROVADO' });

    const dialogo = await gerarSenhaDaBia();
    mockClipboard(() => Promise.reject(new Error('sem permissão')));
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Copiar senha' }));

    expect(within(dialogo).getByRole('alert')).toHaveTextContent('copie manualmente');
    expect(within(dialogo).getByLabelText('Senha temporária')).toHaveTextContent(SENHA_GERADA);
  });

  it('o ADMIN não vê "Gerar senha temporária" para si mesmo nem para quem não está aprovado', async () => {
    backendAdmin([admin, bia]);
    renderComApp(<App />, { rota: '/admin?situacao=TODOS' });

    await screen.findByText('Bia');
    expect(
      within(cartaoDe('Admin')).queryByRole('button', { name: 'Gerar senha temporária' }),
    ).not.toBeInTheDocument();
    expect(
      within(cartaoDe('Bia')).queryByRole('button', { name: 'Gerar senha temporária' }),
    ).not.toBeInTheDocument();
  });

  it('tornar admin avisa que não tem volta e, confirmado, mostra o selo de admin', async () => {
    const fetchMock = backendAdmin([{ ...bia, situacao: 'APROVADO' }]);
    renderComApp(<App />, { rota: '/admin?situacao=APROVADO' });

    await screen.findByText('Bia');
    await userEvent.click(within(cartaoDe('Bia')).getByRole('button', { name: 'Tornar admin' }));

    const dialogo = screen.getByRole('dialog', { name: 'Tornar admin' });
    expect(dialogo).toHaveTextContent('bloquear e gerar senha temporária para qualquer usuário');
    expect(dialogo).toHaveTextContent('não pode ser desfeita');
    expect(fetchMock.mock.calls.some(([url]) => String(url).endsWith('/promover'))).toBe(false);

    await userEvent.click(within(dialogo).getByRole('button', { name: 'Tornar admin' }));

    expect(await screen.findByText('Bia agora é admin.')).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    // A lista é recarregada: o selo "Admin" (fora do grupo de ações) aparece e o botão some
    await waitFor(() =>
      expect(
        within(cartaoDe('Bia')).queryByRole('button', { name: 'Tornar admin' }),
      ).not.toBeInTheDocument(),
    );
    expect(within(cartaoDe('Bia').closest('li')!).getByText('Admin')).toBeInTheDocument();
  });

  it('não mostra "Tornar admin" para quem já é admin nem para quem não está aprovado', async () => {
    backendAdmin([admin, bia]);
    renderComApp(<App />, { rota: '/admin?situacao=TODOS' });

    await screen.findByText('Bia');
    expect(
      within(cartaoDe('Admin')).queryByRole('button', { name: 'Tornar admin' }),
    ).not.toBeInTheDocument();
    expect(
      within(cartaoDe('Bia')).queryByRole('button', { name: 'Tornar admin' }),
    ).not.toBeInTheDocument();
  });

  it('mostra erro com "Tentar de novo" quando a lista não carrega', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: () => Response.json(admin),
      [listaPendentes]: () => erroJson(500, 'Erro interno'),
    });
    renderComApp(<App />, { rota: '/admin' });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar os usuários',
    );
    expect(screen.getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });

  it('o menu mostra "Administração" só para o ADMIN', async () => {
    backendAdmin([]);
    renderComApp(<App />, { rota: '/admin' });

    expect(await screen.findByRole('link', { name: 'Administração' })).toBeInTheDocument();
  });

  it('quem não é ADMIN não vê "Administração" no menu', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: () => Response.json(usuarioFalso()),
      '/actuator/health': () => Response.json({ status: 'UP' }),
    });
    renderComApp(<App />);

    expect(await screen.findByRole('link', { name: 'Contas' })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Administração' })).not.toBeInTheDocument();
  });
});
