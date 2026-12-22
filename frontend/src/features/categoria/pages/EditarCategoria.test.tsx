import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CATEGORIAS } from '@/api/rotas';
import type { Categoria } from '@/api/categorias';
import {
  backendCategorias,
  categoriaFalsa,
  porMetodo,
} from '@/features/categoria/test/backendCategorias';
import { erroJson } from '@/test/backendFalso';
import { dadoFixo } from '@/test/dadoFixo';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const mercado = categoriaFalsa({ id: 'cat-m', nome: 'Mercado' });

describe('EditarCategoria', () => {
  it('renomeia, avisando que o nome muda nos lançamentos antigos, e volta para a lista', async () => {
    let ativas: Categoria[] = [mercado];
    const { corpos } = backendCategorias({
      extras: {
        [ROTAS_CATEGORIAS.categorias]: () => Response.json(ativas),
        [ROTAS_CATEGORIAS.categoria('cat-m')]: porMetodo({
          PUT: () => {
            ativas = [{ ...mercado, nome: 'Supermercado' }];
            return Response.json(ativas[0]);
          },
        }),
      },
    });
    renderComApp(<App />, { rota: '/categorias/cat-m/editar' });

    const nome = await screen.findByLabelText('Nome da categoria');
    expect(nome).toHaveValue('Mercado');
    expect(screen.getByText(/aparece também nos lançamentos antigos/)).toBeInTheDocument();
    expect(dadoFixo('Tipo')).toHaveTextContent('Despesa');
    expect(screen.queryByLabelText('Tipo')).not.toBeInTheDocument();

    await userEvent.clear(nome);
    await userEvent.type(nome, 'Supermercado');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar nome' }));

    expect(await screen.findByRole('list', { name: 'Despesas' })).toHaveTextContent('Supermercado');
    expect(screen.getAllByText('Categoria Supermercado alterada.')).toHaveLength(1);
    expect(corpos[ROTAS_CATEGORIAS.categoria('cat-m')]).toEqual({ nome: 'Supermercado' });
  });

  it('nome repetido mostra a mensagem da API', async () => {
    backendCategorias({
      ativas: [mercado],
      extras: {
        [ROTAS_CATEGORIAS.categoria('cat-m')]: porMetodo({
          PUT: () => erroJson(422, 'Já existe uma categoria de despesa com esse nome.'),
        }),
      },
    });
    renderComApp(<App />, { rota: '/categorias/cat-m/editar' });

    const nome = await screen.findByLabelText('Nome da categoria');
    await userEvent.clear(nome);
    await userEvent.type(nome, 'Lazer');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar nome' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Já existe uma categoria de despesa com esse nome.',
    );
  });

  it('categoria que não está entre as ativas mostra "não encontrada"', async () => {
    backendCategorias({ ativas: [mercado] });
    renderComApp(<App />, { rota: '/categorias/outra/editar' });

    expect(
      await screen.findByText('Categoria não encontrada. Ela pode ter sido arquivada.'),
    ).toBeInTheDocument();
  });

  it('mostra erro com "Tentar de novo" quando a lista não carrega', async () => {
    backendCategorias({
      extras: { [ROTAS_CATEGORIAS.categorias]: () => erroJson(500, 'Erro interno') },
    });
    renderComApp(<App />, { rota: '/categorias/cat-m/editar' });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar a categoria',
    );
    expect(screen.getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });
});
