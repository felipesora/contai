import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaMes, esquemaValor } from '@/api/esquemas';
import { ROTAS_PAINEL } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { ValorApi } from '@/lib/dinheiro';

export const SITUACOES_DA_COMPRA = [
  'SEM_RENDA',
  'CONTA_NEGATIVA',
  'ESPERAR',
  'SO_MOSTRA',
  'RECOMENDA',
] as const;
export const IMPEDIMENTOS = ['SALDO', 'RENDA', 'LIMITE'] as const;
export const AVISOS_DA_COMPRA = [
  'POUCO_USO',
  'GASTO_BAIXO',
  'APERTADO',
  'RECEITA_ATRASADA',
] as const;

/**
 * Desde a etapa anterior, ou desde hoje na primeira, até `ate`: sobra anterior, ou saldo atual, + receitas − despesas −
 * faturas − compra − gasto do dia a dia = sobra. Só a sobra pode ser negativa.
 */
const esquemaEtapa = z.object({
  ate: esquemaData,
  /** Há receita prevista para o dia seguinte. */
  vesperaDeReceber: z.boolean(),
  receitas: esquemaValor,
  despesas: esquemaValor,
  /** Sem esta compra. */
  faturas: esquemaValor,
  /** Um crédito de estorno pode deixá-la menor que as parcelas pagas. */
  compra: esquemaValor,
  /** Quantas vencem de hoje até a data, contando as das etapas anteriores. Null à vista. */
  parcelasPagas: z.number().int().nullable(),
  /** Null com menos de 30 dias de uso. */
  gastoDoDiaADia: esquemaValor.nullable(),
  sobra: esquemaValor,
});

const esquemaConta = z.object({
  /** As mesmas datas em todas as opções e, se for outro, o dia mais apertado da opção. */
  etapas: z.array(esquemaEtapa).min(1),
  /** Null à vista. */
  vencimentoDaPrimeiraParcela: esquemaData.nullable(),
  /** As que vencem depois da última etapa. */
  parcelasAPagar: z.number().int(),
  faltaPagar: esquemaValor,
});

const esquemaOpcao = z.object({
  /** 0 é à vista; 1 é no cartão, em uma vez. */
  parcelas: z.number().int(),
  total: esquemaValor,
  /** Null à vista. */
  valorDaPrimeiraParcela: esquemaValor.nullable(),
  menorSaldo: esquemaValor,
  dataDoMenorSaldo: esquemaData,
  /** O que resta por dia até `sobraAte`. Nunca negativo. */
  sobraPorDia: esquemaValor,
  sobraAte: esquemaData,
  /** No mês mais pesado, com as parcelas que já existem. Null à vista. */
  percentualDaRenda: z.number().nullable(),
  /** Null se a compra cabe. */
  impedimento: z.enum(IMPEDIMENTOS).nullable(),
  apertada: z.boolean(),
  conta: esquemaConta,
});

/** Tudo positivo, menos os saldos e o limite, que podem ser negativos (ADR 0031). */
const esquemaPossoComprar = z.object({
  situacao: z.enum(SITUACOES_DA_COMPRA),
  /** As parcelas da opção escolhida. Null se nenhuma cabe. Em `SO_MOSTRA`, é a que a tela mostra, sem recomendar. */
  recomendada: z.number().int().nullable(),
  contaNegativaEm: esquemaData.nullable(),
  cabeAVistaEm: esquemaData.nullable(),
  avisos: z.array(z.enum(AVISOS_DA_COMPRA)),
  rendimentoParcelando: z.object({ parcelas: z.number().int(), valor: esquemaValor }).nullable(),
  /** À vista primeiro, e depois em ordem de parcelas. Vazia em `SEM_RENDA`. */
  opcoes: z.array(esquemaOpcao),
  considerado: z.object({
    saldoAtual: esquemaValor,
    rendaMensal: esquemaValor,
    despesasFixasMensais: esquemaValor,
    /** As de todos os cartões, no mês da primeira fatura em que a compra entraria. Null sem cartão. */
    parcelasExistentes: z.object({ mes: esquemaMes, valor: esquemaValor }).nullable(),
    /** Null sem cartão ou sem limite cadastrado. */
    limiteDisponivel: esquemaValor.nullable(),
    /** Null com menos de 30 dias de uso, em qualquer situação: aí as projeções não descontam esse gasto. */
    gastoDoDiaADiaMensal: esquemaValor.nullable(),
    diasDeUso: z.number().int(),
    diasConsiderados: z.number().int(),
  }),
});

export type EtapaDaConta = z.infer<typeof esquemaEtapa>;
export type OpcaoDePagamento = z.infer<typeof esquemaOpcao>;
export type RespostaDaCompra = z.infer<typeof esquemaPossoComprar>;

export type PedidoDeCompra = {
  valor: ValorApi;
  /** Null se a pessoa não informou desconto. */
  valorAVista: ValorApi | null;
  parcelasMaximas: number;
  /** Null sem cartão: a resposta só traz a opção à vista. */
  cartaoId: string | null;
};

/** Não grava nada. */
export async function buscarPossoComprar(pedido: PedidoDeCompra) {
  const parametros: Record<string, string> = {
    valor: pedido.valor,
    parcelasMaximas: String(pedido.parcelasMaximas),
  };
  if (pedido.valorAVista !== null) parametros.valorAVista = pedido.valorAVista;
  if (pedido.cartaoId !== null) parametros.cartaoId = pedido.cartaoId;
  return validarResposta(
    esquemaPossoComprar,
    await api<unknown>(ROTAS_PAINEL.possoComprar(parametros)),
  );
}
