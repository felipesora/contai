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
  /** Hoje, só as contas de investimento. Não depende do mês pedido. */
  totalInvestido: esquemaValor,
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
});

export type Saldos = z.infer<typeof esquemaSaldos>;
export type Vencimento = z.infer<typeof esquemaVencimento>;

/** Mais de 24 meses à frente: 422. */
export async function buscarSaldos(mes: Mes) {
  return validarResposta(esquemaSaldos, await api<unknown>(ROTAS_PAINEL.saldos(mes)));
}

/** Os atrasados primeiro, do mais antigo ao mais novo, e depois o que vence até daqui a 30 dias. */
export async function listarVencimentos() {
  return validarResposta(z.array(esquemaVencimento), await api<unknown>(ROTAS_PAINEL.vencimentos));
}
