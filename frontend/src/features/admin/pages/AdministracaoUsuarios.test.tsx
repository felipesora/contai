import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_ADMIN, ROTAS_AUTH } from '@/api/rotas';
import type { Usuario } from '@/features/auth/api/auth';
import { backendFalso, erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';
import { usuarioFalso } from '@/test/usuarios';

afterEach(() => vi.restoreAllMocks());

const admin = usuarioFalso({ id: 'admin-1', nome: 'Admin', papel: 'ADMIN' });
const bia = usuarioFalso({
  id: 'u-2',
  nome: 'Bia',
  email: 'bia@exemplo.com',
  situacao: 'PENDENTE',
});

const listaPendentes = `${ROTAS_ADMIN.usuarios}?situacao=PENDENTE`;

/** Backend com uma lista mutável de usuários: as ações mudam a situação de verdade. */
function backendAdmin(usuarios: Usuario[]) {
  let lista = [...usuarios];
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
    [ROTAS_ADMIN.acaoUsuario('u-2', 'liberar-login')]: () => new Response(null, { status: 204 }),
  });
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

  it('desbloquear e liberar login acontecem sem confirmação', async () => {
    backendAdmin([{ ...bia, situacao: 'BLOQUEADO' }]);
    renderComApp(<App />, { rota: '/admin?situacao=BLOQUEADO' });

    await screen.findByText('Bia');
    await userEvent.click(within(cartaoDe('Bia')).getByRole('button', { name: 'Liberar login' }));
    expect(await screen.findByText('Login de Bia liberado.')).toBeInTheDocument();

    await userEvent.click(within(cartaoDe('Bia')).getByRole('button', { name: 'Desbloquear' }));
    expect(await screen.findByText('Bia foi desbloqueado.')).toBeInTheDocument();
    expect(await screen.findByText('Nenhum usuário bloqueado.')).toBeInTheDocument();
  });

  it('troca de filtro pela URL', async () => {
    backendAdmin([bia, usuarioFalso({ id: 'u-3', nome: 'Caio', situacao: 'APROVADO' })]);
    renderComApp(<App />, { rota: '/admin' });

    await screen.findByText('Bia');
    await userEvent.click(screen.getByRole('button', { name: 'Aprovados' }));

    expect(await screen.findByText('Caio')).toBeInTheDocument();
    expect(screen.queryByText('Bia')).not.toBeInTheDocument();
  });

  it('o ADMIN não vê "Bloquear" na própria linha', async () => {
    backendAdmin([admin]);
    renderComApp(<App />, { rota: '/admin?situacao=TODOS' });

    await screen.findByText('Admin', { selector: 'p' });
    const acoes = within(cartaoDe('Admin'))
      .getAllByRole('button')
      .map((b) => b.textContent);
    expect(acoes).toEqual(['Liberar login']);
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
