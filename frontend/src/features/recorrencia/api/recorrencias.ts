import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaMes, esquemaRegra, esquemaValor } from '@/api/esquemas';
import { ROTAS_RECORRENCIAS } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';
import type { Regra } from '@/lib/regraDeData';

export const TIPOS_MOVIMENTO = ['DESPESA', 'RECEITA'] as const;
export const FREQUENCIAS = ['MENSAL', 'ANUAL'] as const;

export const esquemaRecorrencia = z.object({
  id: z.string(),
  nome: z.string(),
  tipo: z.enum(TIPOS_MOVIMENTO),
  /** Com sinal, como no lançamento: despesa negativa. */
  valor: esquemaValor,
  frequencia: z.enum(FREQUENCIAS),
  /** 1 a 12, só na anual. */
  mesDoAno: z.number().int().nullable(),
  regra: esquemaRegra,
  /** Conta ou cartão: o outro é null. Pode estar arquivado: a recorrência continua com ele até ser editada. */
  conta: z.object({ id: z.string(), nome: z.string(), arquivada: z.boolean() }).nullable(),
  cartao: z.object({ id: z.string(), nome: z.string(), arquivado: z.boolean() }).nullable(),
  /** Pode estar arquivada. Null é "Sem categoria". */
  categoria: z.object({ id: z.string(), nome: z.string() }).nullable(),
  inicio: esquemaMes,
  fim: esquemaMes.nullable(),
  encerrada: z.boolean(),
});

export type Recorrencia = z.infer<typeof esquemaRecorrencia>;
export type TipoMovimento = Recorrencia['tipo'];
export type Frequencia = Recorrencia['frequencia'];

/** De onde sai ou para onde vai: a API aceita um dos dois, e nunca os dois. */
export type Destino = { contaId: string } | { cartaoId: string };

/** Tipo, frequência, mês do ano e início só na criação: depois eles não mudam (ADR 0026). */
export type DadosEditarRecorrencia = {
  nome: string;
  valor: ValorApi;
  categoriaId: string | null;
  regra: Regra;
} & Destino;

export type DadosNovaRecorrencia = DadosEditarRecorrencia & {
  tipo: TipoMovimento;
  frequencia: Frequencia;
  mesDoAno: number | null;
  inicio: Mes;
};

const enviar = (metodo: string, dados: unknown): RequestInit => ({
  method: metodo,
  body: JSON.stringify(dados),
});

/** As não encerradas, em ordem de nome. */
export async function listarRecorrencias() {
  return validarResposta(
    z.array(esquemaRecorrencia),
    await api<unknown>(ROTAS_RECORRENCIAS.recorrencias),
  );
}

export async function listarRecorrenciasEncerradas() {
  return validarResposta(
    z.array(esquemaRecorrencia),
    await api<unknown>(ROTAS_RECORRENCIAS.encerradas),
  );
}

export async function criarRecorrencia(dados: DadosNovaRecorrencia) {
  return validarResposta(
    esquemaRecorrencia,
    await api<unknown>(ROTAS_RECORRENCIAS.recorrencias, enviar('POST', dados)),
  );
}

/** `categoriaId` nulo tira a categoria: para mantê-la, mande o id atual. */
export async function editarRecorrencia(recorrenciaId: string, dados: DadosEditarRecorrencia) {
  return validarResposta(
    esquemaRecorrencia,
    await api<unknown>(ROTAS_RECORRENCIAS.recorrencia(recorrenciaId), enviar('PUT', dados)),
  );
}

/** O último mês é inclusivo. Antes do início ou do último mês confirmado: 422. */
export async function encerrarRecorrencia(recorrenciaId: string, ultimoMes: Mes) {
  return validarResposta(
    esquemaRecorrencia,
    await api<unknown>(ROTAS_RECORRENCIAS.encerrar(recorrenciaId), enviar('POST', { ultimoMes })),
  );
}

/** Só sem nenhum mês confirmado; com algum, a API responde 422 e o caminho é encerrar. */
export async function excluirRecorrencia(recorrenciaId: string) {
  await api<void>(ROTAS_RECORRENCIAS.recorrencia(recorrenciaId), { method: 'DELETE' });
}

export const esquemaPrimeiraData = z.object({
  mesReferencia: esquemaMes,
  data: esquemaData,
  /** A data é anterior a hoje: a recorrência nasce com um atrasado. */
  jaPassou: z.boolean(),
});

export type PrimeiraData = z.infer<typeof esquemaPrimeiraData>;

/**
 * Os parâmetros como a API pede: tipo, frequencia, mesDoAno (só na anual), regraTipo, regraNumero (sem ele no
 * último dia), inicio e noCartao (só no cartão). A data vem do backend, que sabe os feriados (ADR 0025).
 */
export async function buscarPrimeiraData(parametros: Record<string, string>) {
  return validarResposta(
    esquemaPrimeiraData,
    await api<unknown>(ROTAS_RECORRENCIAS.primeiraData(parametros)),
  );
}
