import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaValor } from '@/api/esquemas';
import { rotaDoPrevisto, type AlvoDoPrevisto } from '@/api/previstos';
import { ROTAS_RECORRENCIAS } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import { TIPOS_MOVIMENTO } from '@/features/recorrencia/api/recorrencias';
import type { Mes } from '@/lib/mes';

export const SITUACOES = ['PREVISTO', 'A_CONFIRMAR', 'ATRASADO', 'CONFIRMADO', 'PULADO'] as const;

export const esquemaPrevisto = z.object({
  recorrenciaId: z.string(),
  /** O mês da regra, e não o da data: um aluguel de janeiro pode cair em 01/02 (ADR 0026). */
  mesReferencia: z
    .string()
    .regex(/^\d{4}-\d{2}$/)
    .transform((mes) => mes as Mes),
  nome: z.string(),
  tipo: z.enum(TIPOS_MOVIMENTO),
  /** Calculada pelo backend com a data de hoje dele: a tela não compara datas. */
  situacao: z.enum(SITUACOES),
  data: esquemaData,
  dataAjustada: z.boolean(),
  /** Com sinal. Confirmado: o do lançamento ou da compra; os outros: o da recorrência. */
  valor: esquemaValor,
  /** Conta ou cartão: o outro é null. */
  conta: z.object({ id: z.string(), nome: z.string(), arquivada: z.boolean() }).nullable(),
  cartao: z.object({ id: z.string(), nome: z.string(), arquivado: z.boolean() }).nullable(),
  categoria: z.object({ id: z.string(), nome: z.string() }).nullable(),
  lancamentoId: z.string().nullable(),
  /** Confirmado no cartão; no resto, null. */
  compraId: z.string().nullable(),
  /** O dia em que era esperado, pela regra ou pelo ajuste. No confirmado, `data` é a do pagamento e pode ser outra. */
  dataPrevista: esquemaData.nullish(),
  /** O dia da regra, só quando ela o moveu para dia de banco: a tela explica que era domingo ou feriado. */
  dataDaRegra: esquemaData.nullish(),
});

export const esquemaPrevistos = z.object({
  /** De qualquer mês, do mais antigo para o mais novo. */
  atrasados: z.array(esquemaPrevisto),
  /** O resto do mês pedido, por data. */
  doMes: z.array(esquemaPrevisto),
});

export type Previsto = z.infer<typeof esquemaPrevisto>;
export type Situacao = Previsto['situacao'];
export type Previstos = z.infer<typeof esquemaPrevistos>;

export async function listarPrevistos(mes: Mes) {
  return validarResposta(esquemaPrevistos, await api<unknown>(ROTAS_RECORRENCIAS.previstos(mes)));
}

export async function pularPrevisto(alvo: AlvoDoPrevisto) {
  await api<void>(rotaDoPrevisto(alvo, 'pular'), { method: 'POST' });
}

export async function desfazerPulo(alvo: AlvoDoPrevisto) {
  await api<void>(rotaDoPrevisto(alvo, 'desfazer-pulo'), { method: 'POST' });
}

/** `null` volta para a data da regra. Fora do mês anterior ao seguinte ao de referência: 422. */
export async function ajustarDataPrevisto(alvo: AlvoDoPrevisto, data: string | null) {
  await api<void>(rotaDoPrevisto(alvo, 'data'), { method: 'PUT', body: JSON.stringify({ data }) });
}
