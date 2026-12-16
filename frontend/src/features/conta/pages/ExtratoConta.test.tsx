import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_CONTAS } from '@/api/rotas';
import { backendContas, porMetodo, urlExtrato } from '@/features/conta/test/backendContas';
import { contaFalsa, lancamentoFalso } from '@/features/conta/test/dadosFalsos';
import { erroJson } from '@/test/backendFalso';
import { mesAtual, somarMeses } from '@/lib/mes';
import { renderComApp } from '@/test/renderComApp';

afterEach(() => vi.restoreAllMocks());

const mes = mesAtual();
const nubank = contaFalsa({ id: 'c-1', nome: 'Nubank', saldoAtual: '4100.00' });

describe('ExtratoConta', () => {
  it('mostra o saldo atual, o saldo inicial, os lançamentos e as transferências do mês', async () => {
    backendContas({
      contas: [nubank],
      extratos: {
        [urlExtrato('c-1', mes)]: [
          lancamentoFalso({
            id: 'l-0',
            tipo: 'SALDO_INICIAL',
            valor: '100.00',
            descricao: 'Saldo inicial',
          }),
          lancamentoFalso({ id: 'l-1', descricao: 'Salário', valor: '4000.00' }),
          lancamentoFalso({ id: 'l-2', tipo: 'DESPESA', descricao: null, valor: '-120.50' }),
          lancamentoFalso({
            id: 'l-3',
            tipo: 'TRANSFERENCIA',
            descricao: 'Reserva',
            valor: '-300.00',
          }),
        ],
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });

    expect(await screen.findByRole('heading', { name: 'Nubank' })).toBeInTheDocument();
    expect(screen.getByTestId('saldo-atual')).toHaveTextContent('R$ 4.100,00');

    const lista = await screen.findByRole('list', { name: 'Lançamentos do mês' });
    const linhas = within(lista).getAllByRole('listitem');
    expect(linhas).toHaveLength(4);
    expect(linhas[0]).toHaveTextContent('Saldo inicial');
    expect(linhas[1]).toHaveTextContent('Salário');
    expect(linhas[2]).toHaveTextContent('Despesa');
    expect(linhas[2]).toHaveTextContent('-R$ 120,50');
    expect(linhas[3]).toHaveTextContent('Transferência enviada');
  });

  it('busca o extrato do mês escolhido no cabeçalho', async () => {
    const anterior = somarMeses(mes, -1);
    backendContas({
      contas: [nubank],
      extratos: {
        [urlExtrato('c-1', mes)]: [],
        [urlExtrato('c-1', anterior)]: [lancamentoFalso({ descricao: 'Aluguel' })],
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });

    expect(await screen.findByText(/Nenhum lançamento em/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Mês anterior' }));
    expect(await screen.findByText('Aluguel')).toBeInTheDocument();
  });

  it('mostra erro do extrato com "Tentar de novo"', async () => {
    backendContas({
      contas: [nubank],
      extras: { [urlExtrato('c-1', mes)]: () => erroJson(500, 'Erro interno') },
    });
    renderComApp(<App />, { rota: '/contas/c-1' });

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Não foi possível carregar o extrato',
    );
  });

  it('conta que não está na lista (de outro usuário ou arquivada) aparece como não encontrada', async () => {
    backendContas({ contas: [nubank] });
    renderComApp(<App />, { rota: '/contas/outra' });

    expect(await screen.findByText(/Conta não encontrada/)).toBeInTheDocument();
  });
});

describe('CorrigirSaldo', () => {
  it('envia o novo saldo de hoje e volta para o extrato', async () => {
    const { corpos } = backendContas({
      contas: [nubank],
      extratos: { [urlExtrato('c-1', mes)]: [] },
      extras: {
        [ROTAS_CONTAS.saldoHoje('c-1')]: porMetodo({
          PUT: () => Response.json({ ...nubank, saldoAtual: '4250.75' }),
        }),
      },
    });
    renderComApp(<App />, { rota: '/contas/c-1/saldo-hoje' });

    await userEvent.type(await screen.findByLabelText('Quanto tem nessa conta hoje?'), '4.250,75');
    await userEvent.click(screen.getByRole('button', { name: 'Salvar saldo de hoje' }));

    expect(await screen.findByRole('heading', { name: 'Nubank' })).toBeInTheDocument();
    expect(corpos[ROTAS_CONTAS.saldoHoje('c-1')]).toEqual({ saldoDeHoje: '4250.75' });
  });
});
