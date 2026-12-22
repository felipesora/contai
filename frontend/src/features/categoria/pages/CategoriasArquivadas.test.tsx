import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CATEGORIAS } from '@/api/rotas';
import type { Categoria } from '@/api/categorias';
import { backendCategorias, categoriaFalsa } from '@/features/categoria/test/backendCategorias';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const academia = categoriaFalsa({ id: 'cat-a', nome: 'Academia', arquivada: true });

describe('CategoriasArquivadas', () => {
  it('a tela de Categorias leva às arquivadas, e desarquivar tira a categoria da lista', async () => {
    let arquivadas: Categoria[] = [academia];
    backendCategorias({
      extras: {
        [ROTAS_CATEGORIAS.arquivadas]: () => Response.json(arquivadas),
        [ROTAS_CATEGORIAS.desarquivar('cat-a')]: () => {
          arquivadas = [];
          return new Response(null, { status: 204 });
        },
      },
    });
    renderComApp(<App />, { rota: '/categorias' });

    await userEvent.click(await screen.findByRole('link', { name: 'Categorias arquivadas' }));
    const lista = await screen.findByRole('list', { name: 'Categorias arquivadas' });
    expect(within(lista).getByText('Academia')).toBeInTheDocument();

    await userEvent.click(within(lista).getByRole('button', { name: 'Desarquivar Academia' }));

    expect(await screen.findByText('Você não tem categorias arquivadas.')).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('Categoria Academia desarquivada.');
    expect(screen.getByRole('heading', { name: 'Lista de arquivadas' })).toHaveFocus();
  });

  it('mostra o erro da API ao desarquivar', async () => {
    backendCategorias({
      arquivadas: [academia],
      extras: {
        [ROTAS_CATEGORIAS.desarquivar('cat-a')]: () => erroJson(422, 'A categoria já está ativa.'),
      },
    });
    renderComApp(<App />, { rota: '/categorias/arquivadas' });

    await userEvent.click(await screen.findByRole('button', { name: 'Desarquivar Academia' }));

    await waitFor(() =>
      expect(screen.getByRole('alert')).toHaveTextContent('A categoria já está ativa.'),
    );
  });

  it('mostra o estado vazio', async () => {
    backendCategorias();
    renderComApp(<App />, { rota: '/categorias/arquivadas' });

    expect(await screen.findByText('Você não tem categorias arquivadas.')).toBeInTheDocument();
  });

  it('mostra erro com "Tentar de novo"', async () => {
    backendCategorias({
      extras: { [ROTAS_CATEGORIAS.arquivadas]: () => erroJson(500, 'Erro interno') },
    });
    renderComApp(<App />, { rota: '/categorias/arquivadas' });

    const erro = await screen.findByRole('alert');
    expect(erro).toHaveTextContent('Não foi possível carregar as categorias arquivadas');
    expect(within(erro).getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });

  it('mostra "Carregando" enquanto a lista não chega', async () => {
    backendCategorias({
      extras: { [ROTAS_CATEGORIAS.arquivadas]: () => new Promise<Response>(() => {}) },
    });
    renderComApp(<App />, { rota: '/categorias/arquivadas' });

    const texto = await screen.findByText('Carregando categorias arquivadas…');
    expect(texto.parentElement).toHaveAttribute('role', 'status');
  });
});
