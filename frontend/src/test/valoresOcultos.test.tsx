import { act, fireEvent, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '@/App';
import { ROTAS_LANCAMENTOS, ROTAS_PAINEL } from '@/api/rotas';
import { backendCartoes, cartaoFalso, faturaFalsa } from '@/features/cartao/test/backendCartoes';
import { backendFatura, faturaCompleta, itemFalso } from '@/features/cartao/test/backendFatura';
import { SEM_CATEGORIA } from '@/features/conta/lib/filtrosLancamentos';
import { backendContas } from '@/features/conta/test/backendContas';
import {
  compraPagaFalsa,
  contaFalsa,
  itemDoMesFalso,
  lancamentoFalso,
} from '@/features/conta/test/dadosFalsos';
import {
  backendPainel,
  gastoFalso,
  mesesFalsos,
  vencimentoFalso,
} from '@/features/painel/test/backendPainel';
import { comPoucoUso } from '@/features/painel/test/possoComprarFalso';
import {
  backendRecorrencias,
  recorrenciaFalsa,
} from '@/features/recorrencia/test/backendRecorrencias';
import {
  backendInvestimentos,
  produtoFalso,
} from '@/features/investimento/test/backendInvestimentos';
import { mesAtual } from '@/lib/mes';
import { ocultarValores } from '@/lib/valoresOcultos';
import { dadoFixo } from '@/test/dadoFixo';
import { renderComApp } from '@/test/renderComApp';

const mes = mesAtual();

/** No HTML inteiro, e não só no que se vê: pega também `title`, aria-label e texto de leitor de tela. */
const numeros = () =>
  document.body.innerHTML
    // As coordenadas do desenho das linhas
    .replace(/ points="[^"]*"/g, '')
    .match(/-?R\$(\s|&nbsp;)*\d[\d.,]*|\d,\d{2}\b/g) ?? [];

/** Conta no vermelho e gasto maior que a receita, para as pistas de sinal também terem de sumir. */
const TELAS: { tela: string; rota: string; backend: () => void; pronta: () => Promise<unknown> }[] =
  [
    {
      tela: 'Painel',
      rota: '/',
      backend: () =>
        backendPainel({
          vencimentos: [vencimentoFalso()],
          meses: (ano) =>
            Response.json(
              mesesFalsos(ano, {
                [mes]: { receitas: '900.00', despesas: '1200.00', investimentos: '50.00' },
              }),
            ),
          gastos: () => Response.json([gastoFalso('Mercado', '350.00', '25.00')]),
        }),
      pronta: async () => {
        await screen.findByRole('list', { name: 'Próximos vencimentos' });
        await screen.findByRole('region', { name: 'Saldo previsto' });
        await screen.findByRole('list', { name: 'Gastos por categoria' });
        await screen.findByRole('group', { name: 'Meses do ano' });
      },
    },
    {
      tela: 'Posso comprar?',
      rota: '/posso-comprar',
      backend: () =>
        backendPainel({
          extras: {
            [ROTAS_PAINEL.possoComprar({ valor: '2000.00', parcelasMaximas: '12' })]: () =>
              Response.json(comPoucoUso()),
          },
        }),
      pronta: async () => {
        await userEvent.type(await screen.findByLabelText('Valor da compra'), '2000{Enter}');
        await screen.findByRole('region', { name: 'Formas de pagar' });
      },
    },
    {
      tela: 'Lançamentos',
      rota: '/lancamentos',
      backend: () =>
        backendContas({
          contas: [contaFalsa()],
          doMes: {
            [mes]: [
              itemDoMesFalso(),
              itemDoMesFalso({ id: 'l-2', tipo: 'DESPESA', valor: '-80.00', descricao: 'Feira' }),
              itemDoMesFalso({ id: 'l-3', tipo: 'PAGAMENTO_FATURA', valor: '-50.00' }),
            ],
          },
        }),
      pronta: () => screen.findByText('Feira'),
    },
    {
      tela: 'Lançamentos com compras do cartão',
      rota: `/lancamentos?categoria=${SEM_CATEGORIA}`,
      backend: () =>
        backendContas({
          contas: [contaFalsa()],
          doMes: { [mes]: [itemDoMesFalso()] },
          comprasPagas: [compraPagaFalsa()],
        }),
      pronta: () => screen.findByText('Feira no cartão'),
    },
    {
      tela: 'Contas',
      rota: '/contas',
      backend: () => backendContas({ contas: [contaFalsa({ saldoAtual: '-35.00' })] }),
      pronta: () => screen.findByTestId('saldo-disponivel'),
    },
    {
      tela: 'Extrato',
      rota: '/contas/c-1',
      backend: () =>
        backendContas({
          contas: [contaFalsa({ saldoAtual: '-35.00' })],
          extratos: {
            [ROTAS_LANCAMENTOS.extrato('c-1', mes)]: [
              lancamentoFalso({ tipo: 'DESPESA', valor: '-80.00', descricao: 'Feira' }),
              lancamentoFalso({ id: 'l-0', tipo: 'SALDO_INICIAL', valor: '-20.00' }),
            ],
          },
        }),
      pronta: () => screen.findByText('Feira'),
    },
    {
      tela: 'Cartões',
      rota: '/cartoes',
      backend: () =>
        backendCartoes({
          ativos: [
            cartaoFalso({
              limite: '5000.00',
              limiteDisponivel: '-120.00',
              aPagar: [faturaFalsa({ mesReferencia: '2026-12', situacao: 'ATRASADA' })],
              faturaAtual: faturaFalsa({ total: '30.00' }),
            }),
          ],
        }),
      pronta: () => screen.findByText(/Passou do limite/),
    },
    {
      tela: 'Fatura',
      rota: '/cartoes/k-1?fatura=2027-01',
      backend: () =>
        backendFatura({
          faturas: [
            faturaCompleta({
              situacao: 'SEM_COBRANCA',
              creditoAnterior: '130.00',
              total: '40.00',
              itens: [
                itemFalso(),
                itemFalso({
                  compraId: 'co-2',
                  tipo: 'ESTORNO',
                  valor: '10.00',
                  descricao: 'Troca',
                }),
              ],
            }),
          ],
        }),
      pronta: () => screen.findByText('Troca'),
    },
    {
      tela: 'Investimentos',
      rota: '/investimentos',
      backend: () =>
        backendInvestimentos({
          produtos: [produtoFalso({ rendimento: '-53.50', rendimentoPercentual: '-5.4' })],
          total: { resgatado: '80.00' },
        }),
      pronta: () => screen.findByText('CDB 2028'),
    },
    {
      tela: 'Detalhe do produto',
      rota: '/investimentos/p-1',
      backend: () => backendInvestimentos({ produtos: [produtoFalso()] }),
      pronta: () => screen.findByRole('heading', { name: 'CDB 2028' }),
    },
    {
      tela: 'Recorrências',
      rota: '/recorrencias',
      backend: () => backendRecorrencias({ ativas: [recorrenciaFalsa({ inicio: mes })] }),
      pronta: () => screen.findByRole('region', { name: 'Quanto você gasta por mês' }),
    },
  ];

afterEach(() => {
  vi.restoreAllMocks();
  act(() => ocultarValores(false));
});

describe('valores ocultos', () => {
  it.each(TELAS)('$tela: o olho esconde tudo na hora e mostra de novo', async (caso) => {
    caso.backend();
    renderComApp(<App />, { rota: caso.rota });
    await caso.pronta();
    // Sem isto, uma tela que não carregou passaria no teste
    expect(numeros()).not.toEqual([]);
    const antes = numeros();

    await userEvent.click(screen.getByRole('button', { name: 'Ocultar valores' }));
    expect(numeros()).toEqual([]);
    const tela = screen.getByRole('main');
    expect(tela).toHaveTextContent('R$ ••••');
    expect(tela).not.toHaveTextContent(
      /Passou do limite|a seu favor|Esse valor abate|Está negativo/,
    );
    expect(tela.querySelectorAll('[data-testid^="saldo"] .text-erro')).toHaveLength(0);

    await userEvent.click(screen.getByRole('button', { name: 'Mostrar valores' }));
    expect(numeros()).toEqual(antes);
  });

  it('o leitor de tela ouve "Valor oculto", e não os pontinhos', async () => {
    act(() => ocultarValores(true));
    backendContas({ contas: [contaFalsa()] });
    renderComApp(<App />, { rota: '/contas' });
    const saldo = await screen.findByTestId('saldo-disponivel');
    expect(within(saldo).getByText('Valor oculto')).toBeInTheDocument();
    expect(within(saldo).getByText('R$ ••••')).toHaveAttribute('aria-hidden', 'true');
  });

  it('no pagar fatura, o valor fixo também some', async () => {
    act(() => ocultarValores(true));
    backendCartoes({ ativos: [cartaoFalso({ aPagar: [faturaFalsa({ situacao: 'FECHADA' })] })] });
    renderComApp(<App />, { rota: '/cartoes' });
    await userEvent.click(await screen.findByRole('button', { name: 'Pagar fatura' }));
    expect(dadoFixo('Valor')).toHaveTextContent('R$ ••••');
    expect(screen.getByRole('dialog')).not.toHaveTextContent('350');

    // "Não" à pergunta do saldo diz quanto o saldo muda: também sem o número
    fireEvent.change(screen.getByLabelText('Data'), { target: { value: '2020-01-10' } });
    await userEvent.click(await screen.findByRole('radio', { name: 'Não' }));
    expect(screen.getByText('O saldo da conta muda em R$ ••••.')).toBeInTheDocument();
  });

  it('no registrar estorno, a dica não diz o valor da compra', async () => {
    act(() => ocultarValores(true));
    backendFatura({ faturas: [faturaCompleta({ itens: [itemFalso({ parcelas: 3 })] })] });
    renderComApp(<App />, { rota: '/cartoes/k-1?fatura=2027-01' });
    await userEvent.click(
      await screen.findByRole('link', { name: 'Registrar estorno de Mercado' }),
    );
    expect(await screen.findByText('A compra foi de R$ ••••, em 3 parcelas.')).toBeInTheDocument();
    // O único número é o exemplo do campo vazio
    expect(numeros()).toEqual(['0,00']);
  });

  it('o aviso de saldo não diz quanto a conta tem', async () => {
    act(() => ocultarValores(true));
    backendContas({ contas: [contaFalsa()] });
    renderComApp(<App />, { rota: '/contas/c-1/lancamentos/novo' });
    await userEvent.type(await screen.findByLabelText('Valor'), '5000');
    expect(screen.getByRole('note')).toHaveTextContent(
      /^Esse valor passa do saldo da conta Nubank\.$/,
    );
  });

  it('quem edita continua vendo o que digita', async () => {
    act(() => ocultarValores(true));
    backendPainel({ vencimentos: [vencimentoFalso()] });
    renderComApp(<App />);
    const lista = await screen.findByRole('list', { name: 'Próximos vencimentos' });
    await userEvent.click(within(lista).getByRole('button', { name: 'Paguei' }));
    expect(screen.getByLabelText('Valor')).toHaveValue('1500,00');
  });

  it('o olho só aparece onde há valores', async () => {
    backendContas();
    renderComApp(<App />, { rota: '/categorias/nova' });
    await screen.findByRole('heading', { name: 'Nova categoria' });
    expect(screen.queryByRole('button', { name: 'Ocultar valores' })).not.toBeInTheDocument();
  });
});
