import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaValor } from '@/api/esquemas';
import { ROTAS_RECORRENCIAS } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import { TIPOS_MOVIMENTO } from '@/features/recorrencia/api/recorrencias';
import type { ValorApi } from '@/lib/dinheiro';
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

export type DadosConfirmar = {
  /** Com o sinal do tipo (ADR 0022). */
  valor: ValorApi;
  data: string;
  contaId: string;
  incluidoNoSaldoInicial: boolean;
};

type Alvo = { recorrenciaId: string; mesReferencia: Mes };

const rota = ({ recorrenciaId, mesReferencia }: Alvo, acao: string) =>
  ROTAS_RECORRENCIAS.previsto(recorrenciaId, mesReferencia, acao);

export async function listarPrevistos(mes: Mes) {
  return validarResposta(esquemaPrevistos, await api<unknown>(ROTAS_RECORRENCIAS.previstos(mes)));
}

/** Cria o lançamento e liga o mês a ele. Já confirmado, pulado, data futura ou conta arquivada: 422. */
export async function confirmarPrevisto(alvo: Alvo, dados: DadosConfirmar) {
  await api<unknown>(rota(alvo, 'confirmar'), { method: 'POST', body: JSON.stringify(dados) });
}

export async function pularPrevisto(alvo: Alvo) {
  await api<void>(rota(alvo, 'pular'), { method: 'POST' });
}

export async function desfazerPulo(alvo: Alvo) {
  await api<void>(rota(alvo, 'desfazer-pulo'), { method: 'POST' });
}

/** `null` volta para a data da regra. Fora do mês anterior ao seguinte ao de referência: 422. */
export async function ajustarDataPrevisto(alvo: Alvo, data: string | null) {
  await api<void>(rota(alvo, 'data'), { method: 'PUT', body: JSON.stringify({ data }) });
}
