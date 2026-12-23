import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaMes, esquemaValor } from '@/api/esquemas';
import { ROTAS_PAINEL } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { Mes } from '@/lib/mes';

/** Despesas e faturas vêm negativas, como no resto da API. */
const esquemaSaldos = z.object({
  mes: esquemaMes,
  /** Hoje, sem as contas de investimento. Não depende do mês pedido. */
  saldoAtual: esquemaValor,
  /** O valor atual dos produtos ativos, igual ao da tela Investimentos. Não depende do mês pedido. */
  totalInvestido: esquemaValor,
  /** Null se nenhum produto tem valor informado. */
  rendimentoInvestido: esquemaValor.nullable(),
  /** Total zero e rendimento null também acontecem com um produto: só este campo diz que não há nenhum. */
  temInvestimentos: z.boolean(),
  /** No último dia do mês pedido. Null em mês passado. */
  previsto: z
    .object({
      saldo: esquemaValor,
      receitas: esquemaValor,
      despesas: esquemaValor,
      faturas: esquemaValor,
    })
    .nullable(),
});

/**
 * Só o que já aconteceu no mês, tudo positivo: o gráfico compara tamanhos. Mês futuro vem com os três nulos ("ainda
 * não aconteceu"); mês passado ou atual sem nada vem com "0.00".
 */
const esquemaMesDoAno = z.object({
  mes: esquemaMes,
  receitas: esquemaValor.nullable(),
  despesas: esquemaValor.nullable(),
  investimentos: esquemaValor.nullable(),
});

/** Positivos; um estorno maior que as compras deixa negativo. `categoria` nula é o "Sem categoria". */
const esquemaGastoDaCategoria = z.object({
  categoria: z.object({ id: z.string(), nome: z.string() }).nullable(),
  pago: esquemaValor,
  previsto: esquemaValor,
});

export const TIPOS_VENCIMENTO = ['RECORRENCIA', 'FATURA'] as const;
export const ACOES_VENCIMENTO = ['CONFIRMAR', 'PAGAR'] as const;

const esquemaVencimento = z.object({
  tipo: z.enum(TIPOS_VENCIMENTO),
  /** Calculado pelo backend com a data de hoje dele. */
  atrasado: z.boolean(),
  /** Da ocorrência ou do vencimento da fatura, já com ajuste. */
  data: esquemaData,
  nome: z.string(),
  movimento: z.enum(['RECEITA', 'DESPESA']),
  /** Com sinal. Na fatura, só as compras: é o total que o pagamento precisa bater. */
  valor: esquemaValor,
  /** Na fatura, a que costuma pagar. Null na recorrência de cartão. */
  conta: z.object({ id: z.string(), nome: z.string(), arquivada: z.boolean() }).nullable(),
  /** Na fatura, o dela. Null na recorrência de conta. */
  cartao: z.object({ id: z.string(), nome: z.string() }).nullable(),
  categoria: z.object({ id: z.string(), nome: z.string() }).nullable(),
  /** Null na fatura. */
  recorrenciaId: z.string().nullable(),
  mesReferencia: esquemaMes,
  /** Null na fatura que ainda não fechou: ainda não dá para pagar. */
  acao: z.enum(ACOES_VENCIMENTO).nullable(),
  /** Só na recorrência que a regra moveu para dia de banco: o dia antes de mover. */
  dataDaRegra: esquemaData.nullish(),
});

export type Saldos = z.infer<typeof esquemaSaldos>;
export type Vencimento = z.infer<typeof esquemaVencimento>;
export type MesDoAno = z.infer<typeof esquemaMesDoAno>;
export type GastoDaCategoria = z.infer<typeof esquemaGastoDaCategoria>;

/** Mais de 24 meses à frente: 422. */
export async function buscarSaldos(mes: Mes) {
  return validarResposta(esquemaSaldos, await api<unknown>(ROTAS_PAINEL.saldos(mes)));
}

/** Sempre 12 meses, de janeiro a dezembro. */
export async function buscarMeses(ano: number) {
  return validarResposta(z.array(esquemaMesDoAno), await api<unknown>(ROTAS_PAINEL.meses(ano)));
}

/** Só as categorias com algum valor, da maior soma para a menor. Mais de 24 meses à frente: 422. */
export async function buscarGastosPorCategoria(mes: Mes) {
  return validarResposta(
    z.array(esquemaGastoDaCategoria),
    await api<unknown>(ROTAS_PAINEL.gastosPorCategoria(mes)),
  );
}

/** Os atrasados primeiro, do mais antigo ao mais novo, e depois o que vence até daqui a 30 dias. */
export async function listarVencimentos() {
  return validarResposta(z.array(esquemaVencimento), await api<unknown>(ROTAS_PAINEL.vencimentos));
}
