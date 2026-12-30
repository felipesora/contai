import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_AUTH } from '@/api/rotas';
import { backendFalso } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';
import { usuarioFalso } from '@/test/usuarios';

type Papel = 'USUARIO' | 'ADMIN';

function abrir(rota = '/', papel: Papel = 'USUARIO') {
  backendFalso({ [ROTAS_AUTH.me]: () => Response.json(usuarioFalso({ papel })) });
  return renderComApp(<App />, { rota });
}

// O CSS esconde um dos dois conforme a largura; no jsdom, sem CSS, os dois estão na página
const menuLateral = async () =>
  within(await screen.findByRole('navigation', { name: 'Menu principal' }));
const barra = async () =>
  within(await screen.findByRole('navigation', { name: 'Menu do celular' }));

const destinos = (dentro: ReturnType<typeof within>) =>
  dentro.getAllByRole('link').map((link: HTMLElement) => link.getAttribute('href'));

const TELAS_DO_APP = [
  '/',
  '/cartoes',
  '/categorias',
  '/configuracoes',
  '/contas',
  '/investimentos',
  '/lancamentos',
  '/lancamentos/novo',
  '/posso-comprar',
  '/recorrencias',
];

beforeEach(() => localStorage.clear());
afterEach(() => vi.restoreAllMocks());

describe('menu lateral', () => {
  it('leva a todas as telas, separadas em grupos', async () => {
    abrir();
    const menu = await menuLateral();
    expect(destinos(menu).sort()).toEqual(TELAS_DO_APP);

    const nomes = (grupo: string) =>
      within(menu.getByRole('list', { name: grupo }))
        .getAllByRole('link')
        .map((link) => link.textContent);
    expect(nomes('Dia a dia')).toEqual(['Painel', 'Lançamentos', 'Recorrências', 'Posso comprar?']);
    expect(nomes('Meu dinheiro')).toEqual(['Contas', 'Cartões', 'Investimentos']);
    expect(nomes('Organização')).toEqual(['Categorias']);
  });

  it('só o admin vê Administração', async () => {
    abrir('/', 'ADMIN');
    const menu = await menuLateral();
    expect(menu.getByRole('link', { name: 'Administração' })).toHaveAttribute('href', '/admin');
  });

  it('recolhe só com o teclado, mantém os nomes para o leitor de tela e lembra a escolha', async () => {
    const { unmount } = abrir();
    let menu = await menuLateral();
    menu.getByRole('button', { name: 'Recolher menu' }).focus();
    await userEvent.keyboard('{Enter}');

    expect(menu.getByRole('button', { name: 'Expandir menu' })).toHaveFocus();
    expect(destinos(menu).sort()).toEqual(TELAS_DO_APP);
    expect(menu.getByRole('link', { name: 'Contas' })).toBeInTheDocument();
    expect(menu.getByRole('button', { name: 'Menu de Ana' })).toBeInTheDocument();

    unmount();
    abrir();
    menu = await menuLateral();
    await userEvent.click(menu.getByRole('button', { name: 'Expandir menu' }));
    expect(menu.getByRole('button', { name: 'Recolher menu' })).toBeInTheDocument();
  });

  it('com o localStorage bloqueado, abre expandido e ainda recolhe', async () => {
    const negar = () => {
      throw new DOMException('negado', 'SecurityError');
    };
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(negar);
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(negar);
    abrir();
    const menu = await menuLateral();
    await userEvent.click(menu.getByRole('button', { name: 'Recolher menu' }));
    expect(menu.getByRole('button', { name: 'Expandir menu' })).toBeInTheDocument();
  });
});

describe('rolagem', () => {
  it('trocar de tela volta ao topo', async () => {
    abrir('/mais');
    const main = await screen.findByRole('main');
    main.scrollTop = 500;
    await userEvent.click((await menuLateral()).getByRole('link', { name: 'Contas' }));
    expect(await screen.findByRole('heading', { name: 'Contas' })).toBeInTheDocument();
    expect(screen.getByRole('main')).toBe(main);
    expect(main.scrollTop).toBe(0);
  });
});

describe('navegação do celular', () => {
  it.each<{ papel: Papel; extras: string[] }>([
    { papel: 'USUARIO', extras: [] },
    { papel: 'ADMIN', extras: ['/admin'] },
  ])('a barra e a tela Mais levam a tudo ($papel)', async ({ papel, extras }) => {
    abrir('/', papel);
    const inferior = await barra();
    const daBarra = destinos(inferior);
    expect(daBarra).toEqual(['/', '/lancamentos', '/lancamentos/novo', '/cartoes', '/mais']);

    await userEvent.click(inferior.getByRole('link', { name: 'Mais' }));
    expect(await screen.findByRole('heading', { name: 'Mais' })).toBeInTheDocument();
    const tela = within(screen.getByRole('main'));
    const doMais = destinos(tela);
    expect(tela.getByRole('button', { name: 'Sair' })).toBeInTheDocument();

    const alcancadas = [...daBarra, ...doMais].filter((rota) => rota !== '/mais');
    expect(alcancadas.sort()).toEqual([...TELAS_DO_APP, ...extras].sort());
  });

  it.each([
    { rota: '/mais', atual: 'page' },
    { rota: '/contas/nova', atual: 'true' },
    { rota: '/posso-comprar', atual: 'true' },
    { rota: '/configuracoes', atual: 'true' },
    { rota: '/cartoes', atual: null },
  ])('"Mais" marcado em $rota: $atual', async ({ rota, atual }) => {
    abrir(rota);
    const mais = (await barra()).getByRole('link', { name: 'Mais' });
    expect(mais.getAttribute('aria-current')).toBe(atual);
  });
});
