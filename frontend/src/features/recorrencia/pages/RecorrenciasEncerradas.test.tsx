import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_RECORRENCIAS } from '@/api/rotas';
import type { Recorrencia } from '@/features/recorrencia/api/recorrencias';
import {
  backendRecorrencias,
  porMetodo,
  recorrenciaFalsa,
} from '@/features/recorrencia/test/backendRecorrencias';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const academia = recorrenciaFalsa({
  id: 'r-ac',
  nome: 'Academia',
  valor: '-99.90',
  fim: '2027-03',
  encerrada: true,
  conta: { id: 'c-velha', nome: 'Conta antiga', arquivada: true },
});

describe('RecorrenciasEncerradas', () => {
  it('lista com o último mês, sem o aviso de conta arquivada, e só com excluir', async () => {
    backendRecorrencias({ encerradas: [academia] });
    renderComApp(<App />, { rota: '/recorrencias/encerradas' });

    const lista = await screen.findByRole('list', { name: 'Recorrências encerradas' });
    expect(lista).toHaveTextContent('Academia');
    expect(within(lista).getByText('-R$ 99,90')).toHaveClass('text-erro');
    expect(lista).toHaveTextContent('Último mês: março de 2027');
    expect(lista).not.toHaveTextContent('Escolha outra');
    expect(within(lista).getAllByRole('button')).toHaveLength(1);
    expect(within(lista).queryByRole('link')).not.toBeInTheDocument();
  });

  it('exclui com confirmação', async () => {
    let encerradas: Recorrencia[] = [academia];
    backendRecorrencias({
      extras: {
        [ROTAS_RECORRENCIAS.encerradas]: () => Response.json(encerradas),
        [ROTAS_RECORRENCIAS.recorrencia('r-ac')]: porMetodo({
          DELETE: () => {
            encerradas = [];
            return new Response(null, { status: 204 });
          },
        }),
      },
    });
    renderComApp(<App />, { rota: '/recorrencias/encerradas' });

    await userEvent.click(await screen.findByRole('button', { name: 'Excluir Academia' }));
    const dialogo = screen.getByRole('dialog', { name: 'Excluir recorrência' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir recorrência' }));

    expect(await screen.findByText('Você não tem recorrências encerradas.')).toBeInTheDocument();
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
    expect(screen.getByRole('status')).toHaveTextContent('Recorrência Academia excluída.');
    expect(screen.getByRole('heading', { name: 'Lista de encerradas' })).toHaveFocus();
  });

  it('exclusão recusada mostra a mensagem da API, sem oferecer encerrar', async () => {
    backendRecorrencias({
      encerradas: [academia],
      extras: {
        [ROTAS_RECORRENCIAS.recorrencia('r-ac')]: porMetodo({
          DELETE: () =>
            erroJson(422, 'Esta recorrência já tem meses confirmados e não pode ser excluída.'),
        }),
      },
    });
    renderComApp(<App />, { rota: '/recorrencias/encerradas' });

    await userEvent.click(await screen.findByRole('button', { name: 'Excluir Academia' }));
    const dialogo = screen.getByRole('dialog', { name: 'Excluir recorrência' });
    await userEvent.click(within(dialogo).getByRole('button', { name: 'Excluir recorrência' }));

    expect(await within(dialogo).findByRole('alert')).toHaveTextContent('já tem meses confirmados');
    expect(screen.queryByRole('dialog', { name: 'Encerrar recorrência' })).not.toBeInTheDocument();
  });

  it('mostra "Carregando", erro e vazio', async () => {
    backendRecorrencias({
      extras: { [ROTAS_RECORRENCIAS.encerradas]: () => new Promise<Response>(() => {}) },
    });
    const { unmount } = renderComApp(<App />, { rota: '/recorrencias/encerradas' });
    expect(await screen.findByText('Carregando recorrências encerradas…')).toBeInTheDocument();
    unmount();
    vi.restoreAllMocks();

    backendRecorrencias({
      extras: { [ROTAS_RECORRENCIAS.encerradas]: () => erroJson(500, 'Erro interno') },
    });
    const segundo = renderComApp(<App />, { rota: '/recorrencias/encerradas' });
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar as recorrências encerradas',
    );
    segundo.unmount();
    vi.restoreAllMocks();

    backendRecorrencias();
    renderComApp(<App />, { rota: '/recorrencias/encerradas' });
    expect(await screen.findByText('Você não tem recorrências encerradas.')).toBeInTheDocument();
  });
});
