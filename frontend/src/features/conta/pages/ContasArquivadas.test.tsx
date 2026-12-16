import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CONTAS } from '@/api/rotas';
import { backendContas } from '@/features/conta/test/backendContas';
import { contaFalsa } from '@/features/conta/test/dadosFalsos';
import { erroJson } from '@/test/backendFalso';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

describe('ContasArquivadas', () => {
  it('a tela de Contas leva às arquivadas, que listam cada uma com o saldo', async () => {
    backendContas({
      contas: [contaFalsa({ id: 'c-1', nome: 'Nubank' })],
      arquivadas: [contaFalsa({ id: 'c-9', nome: 'Antiga', arquivada: true, saldoAtual: '42.10' })],
    });
    renderComApp(<App />, { rota: '/contas' });

    await userEvent.click(await screen.findByRole('link', { name: 'Contas arquivadas' }));

    const lista = await screen.findByRole('list', { name: 'Contas arquivadas' });
    const antiga = within(lista).getByRole('link', { name: /Antiga/ });
    expect(antiga).toHaveTextContent('R$ 42,10');
    expect(antiga).toHaveAttribute('href', '/contas/c-9');
    expect(within(lista).queryByText('Nubank')).not.toBeInTheDocument();
  });

  it('mostra o estado vazio', async () => {
    backendContas();
    renderComApp(<App />, { rota: '/contas/arquivadas' });

    expect(await screen.findByText('Você não tem contas arquivadas.')).toBeInTheDocument();
  });

  it('mostra erro com "Tentar de novo"', async () => {
    backendContas({
      extras: { [ROTAS_CONTAS.arquivadas]: () => erroJson(500, 'Erro interno') },
    });
    renderComApp(<App />, { rota: '/contas/arquivadas' });

    const erro = await screen.findByRole('alert');
    expect(erro).toHaveTextContent('Não foi possível carregar as contas arquivadas');
    expect(within(erro).getByRole('button', { name: 'Tentar de novo' })).toBeInTheDocument();
  });
});
