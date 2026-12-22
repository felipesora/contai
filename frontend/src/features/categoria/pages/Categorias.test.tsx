import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CATEGORIAS } from '@/api/rotas';
import type { Categoria } from '@/api/categorias';
import {
  backendCategorias,
  categoriaFalsa,
  chamadas,
  porMetodo,
  totalFalso,
} from '@/features/categoria/test/backendCategorias';
import { mesAtual, somarMeses } from '@/lib/mes';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const mes = mesAtual();
const mercado = categoriaFalsa({ id: 'cat-m', nome: 'Mercado' });
const lazer = categoriaFalsa({ id: 'cat-l', nome: 'Lazer' });
const salario = categoriaFalsa({ id: 'cat-s', nome: 'Salário', tipo: 'RECEITA' });

const linha = (grupo: HTMLElement, nome: string) =>
  within(grupo)
    .getAllByRole('listitem')
    .find((li) => within(li).queryByText(nome) !== null)!;

describe('Categorias', () => {
  it('mostra despesas e receitas com o total do mês, zero, "Sem categoria" e arquivada', async () => {
    backendCategorias({
      ativas: [lazer, mercado, salario],
      totais: {
        [mes]: [
          totalFalso({
            categoria: { id: 'cat-m', nome: 'Mercado', arquivada: false },
            total: '-350.00',
          }),
          totalFalso({
            categoria: { id: 'cat-a', nome: 'Academia', arquivada: true },
            total: '-99.90',
          }),
          totalFalso({ categoria: null, total: '-80.00' }),
          totalFalso({
            categoria: { id: 'cat-s', nome: 'Salário', arquivada: false },
            tipo: 'RECEITA',
            total: '4000.00',
          }),
        ],
      },
    });
    renderComApp(<App />, { rota: '/categorias' });

    const despesas = await screen.findByRole('list', { name: 'Despesas' });
    const receitas = screen.getByRole('list', { name: 'Receitas' });

    expect(linha(despesas, 'Mercado')).toHaveTextContent('-R$ 350,00');
    // Gasto comum não é alerta: nem na linha, nem no total do grupo
    expect(despesas.parentElement!.querySelector('.text-erro')).toBeNull();
    expect(linha(despesas, 'Lazer')).toHaveTextContent('R$ 0,00');
    expect(linha(receitas, 'Salário')).toHaveTextContent('R$ 4.000,00');

    const academia = linha(despesas, 'Academia');
    expect(academia).toHaveTextContent('Arquivada');
    expect(academia).toHaveTextContent('-R$ 99,90');
    expect(within(academia).queryAllByRole('button')).toHaveLength(0);
    expect(within(academia).queryByRole('link')).not.toBeInTheDocument();

    const semCategoriaDespesa = linha(despesas, 'Sem categoria');
    expect(semCategoriaDespesa).toHaveTextContent('-R$ 80,00');
    expect(within(semCategoriaDespesa).queryAllByRole('button')).toHaveLength(0);
    expect(within(semCategoriaDespesa).queryByRole('link')).not.toBeInTheDocument();
    expect(linha(receitas, 'Sem categoria')).toHaveTextContent('R$ 0,00');
    // "Sem categoria" é a última de cada grupo
    expect(within(despesas).getAllByRole('listitem').at(-1)).toBe(semCategoriaDespesa);

    expect(
      within(linha(despesas, 'Mercado')).getByRole('link', { name: 'Editar Mercado' }),
    ).toHaveAttribute('href', '/categorias/cat-m/editar');
    expect(screen.getByRole('button', { name: 'Arquivar Mercado' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Excluir Mercado' })).toBeInTheDocument();
  });

  it('trocar o mês busca os totais daquele mês', async () => {
    const anterior = somarMeses(mes, -1);
    const { fetchMock } = backendCategorias({
      ativas: [mercado],
      totais: {
        [mes]: [
          totalFalso({
            categoria: { id: 'cat-m', nome: 'Mercado', arquivada: false },
            total: '-10.00',
          }),
        ],
        [anterior]: [
          totalFalso({
            categoria: { id: 'cat-m', nome: 'Mercado', arquivada: false },
            total: '-25.00',
          }),
        ],
      },
    });
    renderComApp(<App />, { rota: '/categorias' });

    const despesas = await screen.findByRole('list', { name: 'Despesas' });
    expect(linha(despesas, 'Mercado')).toHaveTextContent('-R$ 10,00');

    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));

    await waitFor(() =>
      expect(linha(screen.getByRole('list', { name: 'Despesas' }), 'Mercado')).toHaveTextContent(
        '-R$ 25,00',
      ),
    );
    expect(chamadas(fetchMock)).toContain(`GET ${ROTAS_CATEGORIAS.totais(anterior)}`);
  });

  it('arquiva com confirmação e atualiza a lista', async () => {
    let ativas: Categoria[] = [mercado, lazer];
    backendCategorias({
      extras: {
        [ROTAS_CATEGORIAS.categorias]: () => Response.json(ativas),
        [ROTAS_CATEGORIAS.arquivar('cat-m')]: () => {
          ativas = [lazer];
          return new Response(null, { status: 204 });
        },
      },
    });
    renderComApp(<App />, { rota: '/categorias' });

    await userEvent.click(await screen.findByRole('button', { name: 'Arquivar Mercado' }));
    const dialogo = screen.getByRole('dialog', { name: 'Arquivar categoria' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Arquivar categoria' }));

    await waitFor(() => expect(screen.queryByText('Mercado')).not.toBeInTheDocument());
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(screen.getByText('Lazer')).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('Categoria Mercado arquivada.');
    // O botão que abriu o diálogo saiu da tela
    expect(screen.getByRole('heading', { name: 'Suas categorias' })).toHaveFocus();
  });

  it('exclui a categoria sem lançamentos, e o foco fica na lista mesmo sem nenhuma', async () => {
    let ativas: Categoria[] = [lazer];
    const { fetchMock } = backendCategorias({
      extras: {
        [ROTAS_CATEGORIAS.categorias]: () => Response.json(ativas),
        [ROTAS_CATEGORIAS.categoria('cat-l')]: porMetodo({
          DELETE: () => {
            ativas = [];
            return new Response(null, { status: 204 });
          },
        }),
      },
    });
    renderComApp(<App />, { rota: '/categorias' });

    await userEvent.click(await screen.findByRole('button', { name: 'Excluir Lazer' }));
    const dialogo = screen.getByRole('dialog', { name: 'Excluir categoria' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir categoria' }));

    await waitFor(() => expect(screen.queryByText('Lazer')).not.toBeInTheDocument());
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(chamadas(fetchMock)).toContain(`DELETE ${ROTAS_CATEGORIAS.categoria('cat-l')}`);
    expect(screen.getByRole('status')).toHaveTextContent('Categoria Lazer excluída.');
    expect(screen.getByRole('heading', { name: 'Suas categorias' })).toHaveFocus();
  });

  it('excluir recusado por ter lançamentos oferece arquivar', async () => {
    const { fetchMock } = backendCategorias({
      ativas: [mercado],
      extras: {
        [ROTAS_CATEGORIAS.categoria('cat-m')]: porMetodo({
          DELETE: () =>
            erroJson(422, 'A categoria tem lançamentos. Arquive-a para tirar das opções.'),
        }),
        [ROTAS_CATEGORIAS.arquivar('cat-m')]: () => new Response(null, { status: 204 }),
      },
    });
    renderComApp(<App />, { rota: '/categorias' });

    await userEvent.click(await screen.findByRole('button', { name: 'Excluir Mercado' }));
    await userEvent.click(
      within(screen.getByRole('dialog', { name: 'Excluir categoria' })).getByRole('button', {
        name: 'Excluir categoria',
      }),
    );

    const dialogo = await screen.findByRole('dialog', { name: 'Arquivar categoria' });
    expect(dialogo).toHaveTextContent('tem lançamentos e por isso não pode ser excluída');
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Arquivar categoria' }));

    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(chamadas(fetchMock)).toContain(`POST ${ROTAS_CATEGORIAS.arquivar('cat-m')}`);
  });

  it('mostra "Carregando" enquanto as listas não chegam', async () => {
    backendCategorias({
      extras: { [ROTAS_CATEGORIAS.categorias]: () => new Promise<Response>(() => {}) },
    });
    renderComApp(<App />, { rota: '/categorias' });

    expect(await screen.findByText('Carregando categorias…')).toBeInTheDocument();
  });

  it('mostra o estado vazio com o atalho para criar a primeira categoria', async () => {
    backendCategorias();
    renderComApp(<App />, { rota: '/categorias' });

    expect(await screen.findByText('Você ainda não tem categorias.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Criar a primeira categoria' })).toHaveAttribute(
      'href',
      '/categorias/nova',
    );
  });

  it('mostra erro com "Tentar de novo" quando os totais não carregam', async () => {
    backendCategorias({
      ativas: [mercado],
      extras: { [ROTAS_CATEGORIAS.totais(mes)]: () => erroJson(500, 'Erro interno') },
    });
    renderComApp(<App />, { rota: '/categorias' });

    const erro = await screen.findByRole('alert');
    expect(erro).toHaveTextContent('Não foi possível carregar as categorias');
    expect(within(erro).getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });
});
