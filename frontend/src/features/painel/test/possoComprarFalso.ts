import type {
  EtapaDaConta,
  OpcaoDePagamento,
  RespostaDaCompra,
} from '@/features/painel/api/possoComprar';
import { deCentavos, paraCentavos } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';

type Conta = OpcaoDePagamento['conta'];

/** Por padrão, um dia, até a véspera do salário: só o gasto do dia a dia sai dos R$ 1.800,00. */
export function etapaFalsa(dados: Partial<EtapaDaConta> = {}): EtapaDaConta {
  return {
    ate: '2027-01-06',
    vesperaDeReceber: true,
    receitas: '0.00',
    despesas: '0.00',
    faturas: '0.00',
    compra: '0.00',
    parcelasPagas: 0,
    gastoDoDiaADia: '49.32',
    sobra: '1750.68',
    ...dados,
  };
}

/** Por padrão, em 3x: a primeira parcela sai na segunda etapa, e faltam duas. */
export function contaFalsa(dados: Partial<Conta> = {}): Conta {
  return {
    etapas: [
      etapaFalsa(),
      etapaFalsa({
        ate: '2027-03-06',
        receitas: '8000.00',
        despesas: '3000.00',
        faturas: '600.00',
        compra: '666.68',
        parcelasPagas: 1,
        gastoDoDiaADia: '2909.58',
        sobra: '2574.42',
      }),
    ],
    vencimentoDaPrimeiraParcela: '2027-02-11',
    parcelasAPagar: 2,
    faltaPagar: '1333.32',
    ...dados,
  };
}

/** À vista, tudo sai na primeira etapa. */
const CONTA_A_VISTA: Conta = {
  etapas: [
    etapaFalsa({ compra: '2000.00', parcelasPagas: null, sobra: '-249.32' }),
    etapaFalsa({
      ate: '2027-03-06',
      receitas: '8000.00',
      despesas: '3000.00',
      faturas: '600.00',
      parcelasPagas: null,
      gastoDoDiaADia: '2909.58',
      sobra: '1241.10',
    }),
  ],
  vencimentoDaPrimeiraParcela: null,
  parcelasAPagar: 0,
  faltaPagar: '0.00',
};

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
    conta: CONTA_A_VISTA,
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

/** As sobras voltam a ter o gasto que saiu. */
function semGasto(etapas: EtapaDaConta[]): EtapaDaConta[] {
  let gasto = 0n;
  return etapas.map((etapa) => {
    gasto += paraCentavos(etapa.gastoDoDiaADia ?? '0.00');
    return {
      ...etapa,
      gastoDoDiaADia: null,
      sobra: deCentavos(paraCentavos(etapa.sobra) + gasto),
    };
  });
}

/** Com 10 dias de uso: o gasto do dia a dia ainda não é conhecido. */
export function comPoucoUso(dados: Partial<RespostaDaCompra> = {}): RespostaDaCompra {
  const resposta = respostaFalsa({ situacao: 'SO_MOSTRA', ...dados });
  return {
    ...resposta,
    opcoes: resposta.opcoes.map((opcao) => ({
      ...opcao,
      conta: { ...opcao.conta, etapas: semGasto(opcao.conta.etapas) },
    })),
    considerado: {
      ...resposta.considerado,
      gastoDoDiaADiaMensal: null,
      diasDeUso: 10,
      diasConsiderados: 0,
    },
  };
}
