import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaMes, esquemaRegra, esquemaValor } from '@/api/esquemas';
import { ROTAS_CARTOES } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';

export const SITUACOES_FATURA = [
  'PAGA',
  'FUTURA',
  'ABERTA',
  'SEM_COBRANCA',
  'FECHADA',
  'ATRASADA',
] as const;

export const esquemaFaturaResumida = z.object({
  /** O mês do vencimento pela regra (ADR 0027). */
  mesReferencia: esquemaMes,
  fechamento: esquemaData,
  vencimento: esquemaData,
  situacao: z.enum(SITUACOES_FATURA),
  /** Negativo é o que a pessoa deve; positivo, crédito. Já com o crédito da fatura anterior. */
  total: esquemaValor,
  /** O mês da fatura paga que quitou esta junto: com ele, ela não muda mais (ADR 0027). Null nas outras. */
  quitadaNaFatura: esquemaMes.nullable(),
});

export const esquemaCartao = z.object({
  id: z.string(),
  nome: z.string(),
  arquivado: z.boolean(),
  fechamento: esquemaRegra,
  vencimento: esquemaRegra,
  /** A que costuma pagar a fatura. Pode estar arquivada: o cartão continua com ela até ser editado. */
  conta: z.object({ id: z.string(), nome: z.string(), arquivada: z.boolean() }),
  limite: esquemaValor.nullable(),
  /** A que recebe as compras de hoje. */
  faturaAtual: esquemaFaturaResumida,
  /** As fechadas e atrasadas, da mais antiga para a mais nova. */
  aPagar: z.array(esquemaFaturaResumida),
  /** Desconta tudo que não foi pago, inclusive as parcelas futuras. Null sem limite. */
  limiteDisponivel: esquemaValor.nullable(),
});

export type Cartao = z.infer<typeof esquemaCartao>;
export type FaturaResumida = z.infer<typeof esquemaFaturaResumida>;

/** Os ativos, em ordem de nome. */
export async function listarCartoes() {
  return validarResposta(z.array(esquemaCartao), await api<unknown>(ROTAS_CARTOES.cartoes));
}

const esquemaResumo = z.object({
  mesReferencia: esquemaMes,
  fechamento: esquemaData,
  vencimento: esquemaData,
  situacao: z.enum(SITUACOES_FATURA),
});

/** Se `sugerida` não está em `opcoes`, a compra nessa data só é aceita em outra fatura. */
const esquemaFaturaDaCompra = z.object({ sugerida: esquemaResumo, opcoes: z.array(esquemaResumo) });

export type ResumoDaFatura = z.infer<typeof esquemaResumo>;
export type FaturaDaCompra = z.infer<typeof esquemaFaturaDaCompra>;

export async function buscarFaturaDaCompra(cartaoId: string, data: string) {
  return validarResposta(
    esquemaFaturaDaCompra,
    await api<unknown>(ROTAS_CARTOES.faturaDaCompra(cartaoId, data)),
  );
}

export type DadosPagar = {
  data: string;
  contaId: string;
  /** O que a pessoa viu, com sinal: se mudou desde então, a API recusa. */
  total: ValorApi;
  incluidoNoSaldoInicial: boolean;
};

/** Cria o lançamento que tira o dinheiro da conta. Só fatura fechada ou atrasada. */
export async function pagarFatura(cartaoId: string, mes: Mes, dados: DadosPagar) {
  await api<unknown>(ROTAS_CARTOES.pagar(cartaoId, mes), {
    method: 'POST',
    body: JSON.stringify(dados),
  });
}
