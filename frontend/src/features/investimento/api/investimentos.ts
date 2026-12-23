import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaValor } from '@/api/esquemas';
import { ROTAS_INVESTIMENTOS } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { ValorApi } from '@/lib/dinheiro';

/** Com uma casa: "3.9". */
const esquemaPercentual = z.string().regex(/^-?\d+\.\d$/);

/**
 * Um produto. Os números vêm calculados do backend (ADR 0030). Sem nenhum valor informado, o rendimento, o percentual e
 * a data são nulos: ainda não se sabe quanto rendeu.
 */
const esquemaInvestimento = z.object({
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

const esquemaDetalhe = esquemaInvestimento.extend({
  historico: z.array(
    z.object({
      // Receita e despesa só existem em dado de antes da ADR 0030
      tipo: z.enum(['VALOR', 'APLICACAO', 'RESGATE', 'RECEITA', 'DESPESA']),
      id: z.string(),
      transferenciaId: z.string().nullable(),
      data: esquemaData,
      valor: esquemaValor,
      variacao: esquemaValor.nullable(),
      descricao: z.string().nullable(),
      conta: z.object({ id: z.string(), nome: z.string(), arquivada: z.boolean() }).nullable(),
    }),
  ),
});

export type Investimento = z.infer<typeof esquemaInvestimento>;
export type TotalInvestido = z.infer<typeof esquemaTotal>;
export type Investimentos = z.infer<typeof esquemaInvestimentos>;
export type InvestimentoDetalhado = z.infer<typeof esquemaDetalhe>;

/** Uma, e só uma, das duas formas: a API recusa nenhuma ou as duas. */
export type DadosNovoInvestimento = {
  nome: string;
  tipo: string;
  instituicao: string | null;
} & (
  | { jaAplicado: { aplicado: ValorApi; valorHoje: ValorApi | null } }
  | {
      aplicacao: {
        contaId: string;
        valor: ValorApi;
        data: string;
        /** Só no dia do saldo informado da conta. Ausente, vale não. */
        incluidoNoSaldoDaConta?: boolean;
      };
    }
);

export async function listarInvestimentos({ arquivados }: { arquivados: boolean }) {
  const rota = arquivados ? ROTAS_INVESTIMENTOS.arquivados : ROTAS_INVESTIMENTOS.investimentos;
  return validarResposta(esquemaInvestimentos, await api<unknown>(rota));
}

export async function detalharInvestimento(produtoId: string) {
  return validarResposta(
    esquemaDetalhe,
    await api<unknown>(ROTAS_INVESTIMENTOS.investimento(produtoId)),
  );
}

export async function criarInvestimento(dados: DadosNovoInvestimento) {
  const resposta = await api<unknown>(ROTAS_INVESTIMENTOS.investimentos, {
    method: 'POST',
    body: JSON.stringify(dados),
  });
  return validarResposta(esquemaDetalhe, resposta);
}
