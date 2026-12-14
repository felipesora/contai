import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_AUTH } from '@/api/rotas';
import { backendFalso, erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';
import { sessaoMutavel, usuarioFalso } from '@/test/usuarios';

afterEach(() => vi.restoreAllMocks());

describe('AcessoRecusado', () => {
  it('"Pedir acesso de novo" reabre o pedido e mostra a tela de espera', async () => {
    const sessao = sessaoMutavel(usuarioFalso({ situacao: 'RECUSADO' }));
    backendFalso({
      [ROTAS_AUTH.me]: sessao.responder,
      [ROTAS_AUTH.solicitarAcesso]: () => {
        sessao.definir(usuarioFalso({ situacao: 'PENDENTE' }));
        return new Response(null, { status: 204 });
      },
    });
    renderComApp(<App />);

    await userEvent.click(await screen.findByRole('button', { name: 'Pedir acesso de novo' }));

    expect(
      await screen.findByRole('heading', { name: 'Aguardando aprovação' }),
    ).toBeInTheDocument();
  });

  it('mostra o erro quando o pedido falha', async () => {
    backendFalso({
      [ROTAS_AUTH.me]: () => Response.json(usuarioFalso({ situacao: 'RECUSADO' })),
      [ROTAS_AUTH.solicitarAcesso]: () => erroJson(422, 'Transição de situação inválida.'),
    });
    renderComApp(<App />);

    await userEvent.click(await screen.findByRole('button', { name: 'Pedir acesso de novo' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Transição de situação inválida.');
  });
});
