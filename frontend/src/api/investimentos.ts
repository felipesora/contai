import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaValor } from '@/api/esquemas';
import { ROTAS_INVESTIMENTOS } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';

/** Com uma casa: "3.9". */
const esquemaPercentual = z.string().regex(/^-?\d+\.\d$/);

/**
 * Um produto. Os números vêm calculados do backend (ADR 0030). Sem nenhum valor informado, o rendimento, o percentual e
 * a data são nulos: ainda não se sabe quanto rendeu.
 */
export const esquemaInvestimento = z.object({
  id: z.string(),
  nome: z.string(),
  tipo: z.string(),
  instituicao: z.string().nullable(),
  valorAtual: esquemaValor,
  aplicado: esquemaValor,
  resgatado: esquemaValor,
  rendimento: esquemaValor.nullable(),
  rendimentoPercentual: esquemaPercentual.nullable(),
  atualizadoEm: esquemaData.nullable(),
  aplicadoInicial: esquemaValor,
  dataReferencia: esquemaData,
  arquivado: z.boolean(),
});

/** `rendimento` soma só os produtos com valor informado, e é nulo se nenhum tiver. */
const esquemaTotal = z.object({
  valorAtual: esquemaValor,
  aplicado: esquemaValor,
  resgatado: esquemaValor,
  rendimento: esquemaValor.nullable(),
  rendimentoPercentual: esquemaPercentual.nullable(),
});

const esquemaInvestimentos = z.object({
  total: esquemaTotal,
  produtos: z.array(esquemaInvestimento),
});

export type Investimento = z.infer<typeof esquemaInvestimento>;
export type TotalInvestido = z.infer<typeof esquemaTotal>;

export async function listarInvestimentos({ arquivados }: { arquivados: boolean }) {
  const rota = arquivados ? ROTAS_INVESTIMENTOS.arquivados : ROTAS_INVESTIMENTOS.investimentos;
  return validarResposta(esquemaInvestimentos, await api<unknown>(rota));
}
