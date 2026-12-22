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
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

describe('NovaCategoria', () => {
  it('cria a categoria com nome e tipo e volta para a lista', async () => {
    let ativas: Categoria[] = [];
    const { corpos } = backendCategorias({
      extras: {
        [ROTAS_CATEGORIAS.categorias]: porMetodo({
          GET: () => Response.json(ativas),
          POST: () => {
            const criada = categoriaFalsa({ id: 'cat-9', nome: 'Freela', tipo: 'RECEITA' });
            ativas = [criada];
            return Response.json(criada, { status: 201 });
          },
        }),
      },
    });
    renderComApp(<App />, { rota: '/categorias/nova' });

    await userEvent.type(await screen.findByLabelText('Nome da categoria'), '  Freela ');
    await userEvent.selectOptions(screen.getByLabelText('Tipo'), 'RECEITA');
    await userEvent.click(screen.getByRole('button', { name: 'Criar categoria' }));

    expect(await screen.findByRole('list', { name: 'Receitas' })).toHaveTextContent('Freela');
    expect(screen.getAllByText('Categoria Freela criada.')).toHaveLength(1);
    expect(corpos[ROTAS_CATEGORIAS.categorias]).toEqual({ nome: 'Freela', tipo: 'RECEITA' });
  });

  it('nome repetido mostra a mensagem da API', async () => {
    backendCategorias({
      extras: {
        [ROTAS_CATEGORIAS.categorias]: porMetodo({
          GET: () => Response.json([]),
          POST: () => erroJson(422, 'Já existe uma categoria de despesa com esse nome.'),
        }),
      },
    });
    renderComApp(<App />, { rota: '/categorias/nova' });

    await userEvent.type(await screen.findByLabelText('Nome da categoria'), 'Mercado');
    await userEvent.click(screen.getByRole('button', { name: 'Criar categoria' }));

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Já existe uma categoria de despesa com esse nome.',
    );
  });

  it('pede o nome antes de enviar', async () => {
    const { corpos } = backendCategorias();
    renderComApp(<App />, { rota: '/categorias/nova' });

    await userEvent.click(await screen.findByRole('button', { name: 'Criar categoria' }));

    expect(await screen.findByText('Informe o nome da categoria.')).toBeInTheDocument();
    expect(corpos).toEqual({});
  });
});
