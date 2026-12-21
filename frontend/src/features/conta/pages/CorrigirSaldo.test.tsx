import { screen, waitFor } from '@testing-library/react';
import App from '@/App';
import { ROTAS_CONTAS } from '@/api/rotas';
import { backendContas } from '@/features/conta/test/backendContas';
import { contaFalsa } from '@/features/conta/test/dadosFalsos';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const comLancamentosDeHoje = (quantidade: number, total: string) =>
  backendContas({
    contas: [contaFalsa()],
    extras: { [ROTAS_CONTAS.saldoHoje('c-1')]: () => Response.json({ quantidade, total }) },
  });

describe('CorrigirSaldo', () => {
  it('avisa com a contagem e o total que o backend calculou', async () => {
    // Roteiro da issue #218: um freela já incluído numa correção anterior e sete lançamentos depois dela
    comLancamentosDeHoje(7, '-1650.00');
    renderComApp(<App />, { rota: '/contas/c-1/saldo-hoje' });

    const aviso = await screen.findByRole('note');
    expect(aviso).toHaveTextContent(
      'Os lançamentos de hoje que você já registrou (7 lançamentos, total -R$ 1.650,00) vão ser considerados como já incluídos nesse valor.',
    );
    expect(screen.getByText(/Exemplo: se o banco mostra R\$ 2\.000,00/)).toBeInTheDocument();
  });

  it('com um lançamento, escreve no singular', async () => {
    comLancamentosDeHoje(1, '500.00');
    renderComApp(<App />, { rota: '/contas/c-1/saldo-hoje' });

    expect(await screen.findByRole('note')).toHaveTextContent('(1 lançamento, total R$ 500,00)');
  });

  it('sem lançamentos a incluir, não mostra o aviso', async () => {
    const { fetchMock } = comLancamentosDeHoje(0, '0.00');
    renderComApp(<App />, { rota: '/contas/c-1/saldo-hoje' });

    expect(
      await screen.findByRole('heading', { name: 'Corrigir saldo de hoje' }),
    ).toBeInTheDocument();
    await waitFor(() =>
      expect(fetchMock).toHaveBeenCalledWith(ROTAS_CONTAS.saldoHoje('c-1'), expect.anything()),
    );
    expect(screen.queryByRole('note')).not.toBeInTheDocument();
  });
});
