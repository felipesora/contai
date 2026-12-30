import type { OpcaoDePagamento, RespostaDaCompra } from '@/features/painel/api/possoComprar';
import type { Mes } from '@/lib/mes';

type Conta = OpcaoDePagamento['conta'];

/** Por padrão, um dia, até a véspera do salário: só o gasto do dia a dia sai dos R$ 1.800,00. */
export function contaFalsa(dados: Partial<Conta> = {}): Conta {
  return {
    ate: '2027-01-06',
    dias: 1,
    vesperaDeReceber: true,
    receitas: '0.00',
    despesas: '0.00',
    faturas: '0.00',
    compra: '0.00',
    parcelasPagas: 0,
    vencimentoDaPrimeiraParcela: '2027-02-11',
    gastoDoDiaADia: '49.32',
    sobra: '1750.68',
    ...dados,
  };
}

/** Por padrão, em 3x de R$ 666,68, cabendo com folga, com o menor saldo em 6 de janeiro de 2027. */
export function opcaoFalsa(dados: Partial<OpcaoDePagamento> = {}): OpcaoDePagamento {
  return {
    parcelas: 3,
    total: '2000.00',
    valorDaPrimeiraParcela: '666.68',
    menorSaldo: '1750.68',
    dataDoMenorSaldo: '2027-01-06',
    sobraPorDia: '73.90',
    sobraAte: '2027-02-06',
    percentualDaRenda: 24,
    impedimento: null,
    apertada: false,
    conta: contaFalsa(),
    ...dados,
  };
}

export const aVista = (dados: Partial<OpcaoDePagamento> = {}) =>
  opcaoFalsa({
    parcelas: 0,
    valorDaPrimeiraParcela: null,
    percentualDaRenda: null,
    menorSaldo: '-249.32',
    impedimento: 'SALDO',
    conta: contaFalsa({
      compra: '2000.00',
      parcelasPagas: null,
      vencimentoDaPrimeiraParcela: null,
      sobra: '-249.32',
    }),
    ...dados,
  });

/** Por padrão, recomenda 3x: à vista falta saldo, e 1x e 2x pesam na renda. */
export function respostaFalsa(dados: Partial<RespostaDaCompra> = {}): RespostaDaCompra {
  return {
    situacao: 'RECOMENDA',
    recomendada: 3,
    contaNegativaEm: null,
    cabeAVistaEm: null,
    avisos: [],
    rendimentoParcelando: null,
    opcoes: [
      aVista(),
      opcaoFalsa({
        parcelas: 1,
        valorDaPrimeiraParcela: '2000.00',
        percentualDaRenda: 57.5,
        impedimento: 'RENDA',
      }),
      opcaoFalsa({
        parcelas: 2,
        valorDaPrimeiraParcela: '1000.00',
        percentualDaRenda: 32.5,
        impedimento: 'RENDA',
      }),
      opcaoFalsa(),
    ],
    considerado: {
      saldoAtual: '1800.00',
      rendaMensal: '4000.00',
      despesasFixasMensais: '1500.00',
      parcelasExistentes: { mes: '2027-02' as Mes, valor: '300.00' },
      limiteDisponivel: '7100.00',
      gastoDoDiaADiaMensal: '1350.00',
      diasDeUso: 180,
      diasConsiderados: 90,
    },
    ...dados,
  };
}

const SEM_SALDO: Partial<Conta> = { gastoDoDiaADia: null, sobra: '-200.00' };
const ATE_A_SOBRA: Partial<Conta> = {
  ate: '2027-02-06',
  dias: 32,
  receitas: '4000.00',
  despesas: '1500.00',
  faturas: '1935.20',
  gastoDoDiaADia: null,
  sobra: '2364.80',
};

/** Com 10 dias de uso: o gasto do dia a dia ainda não é conhecido. */
export function comPoucoUso(dados: Partial<RespostaDaCompra> = {}): RespostaDaCompra {
  const resposta = respostaFalsa({ situacao: 'SO_MOSTRA', ...dados });
  return {
    ...resposta,
    opcoes: resposta.opcoes.map((opcao) => ({
      ...opcao,
      conta: { ...opcao.conta, ...(opcao.impedimento === 'SALDO' ? SEM_SALDO : ATE_A_SOBRA) },
    })),
    considerado: {
      ...resposta.considerado,
      gastoDoDiaADiaMensal: null,
      diasDeUso: 10,
      diasConsiderados: 0,
    },
  };
}
