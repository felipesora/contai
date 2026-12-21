import { screen, waitFor } from '@testing-library/react';
import App from '@/App';
import { backendContas, urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import { hojeIso } from '@/lib/datas';
import { mesAtual } from '@/lib/mes';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const hoje = hojeIso();
const ontem = '2000-01-01';

describe('CorrigirSaldo', () => {
  it('avisa que os lançamentos de hoje já contam como incluídos no valor informado', async () => {
    backendContas({
      contas: [contaFalsa()],
      extratos: {
        [urlExtrato('c-1', mesAtual())]: [
          lancamentoFalso({ id: 'l-0', tipo: 'SALDO_INICIAL', valor: '100.00', data: hoje }),
          lancamentoFalso({ id: 'l-1', valor: '500.00', data: hoje }),
          lancamentoFalso({ id: 'l-2', valor: '80.00', data: ontem }),
        ],
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1/saldo-hoje' });

    const aviso = await screen.findByRole('note');
    expect(aviso).toHaveTextContent(
      'Os lançamentos de hoje que você já registrou (1 lançamento, total R$ 500,00) vão ser considerados como já incluídos nesse valor.',
    );
    expect(screen.getByText(/Exemplo: se o banco mostra R\$ 2\.000,00/)).toBeInTheDocument();
  });

  it('sem lançamentos hoje, não mostra o aviso', async () => {
    const { fetchMock } = backendContas({
      contas: [contaFalsa()],
      extratos: {
        [urlExtrato('c-1', mesAtual())]: [lancamentoFalso({ valor: '80.00', data: ontem })],
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1/saldo-hoje' });

    expect(
      await screen.findByRole('heading', { name: 'Corrigir saldo de hoje' }),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(fetchMock).toHaveBeenCalledWith(urlExtrato('c-1', mesAtual()), expect.anything()),
    );
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });
});
