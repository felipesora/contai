import { z } from 'zod';
import { api } from '@/api/client';
import { esquemaData, esquemaValor } from '@/api/esquemas';
import { esquemaInvestimento } from '@/api/investimentos';
import type { DadosMovimentacao } from '@/api/movimentacoes';
import { ROTAS_INVESTIMENTOS, ROTAS_LANCAMENTOS } from '@/api/rotas';
import { validarResposta } from '@/api/validarResposta';
import type { ValorApi } from '@/lib/dinheiro';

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
      // Só em aplicação e resgate
      incluidoNoSaldoDaConta: z.boolean().nullable(),
      conta: z.object({ id: z.string(), nome: z.string(), arquivada: z.boolean() }).nullable(),
    }),
  ),
});

export type InvestimentoDetalhado = z.infer<typeof esquemaDetalhe>;
export type ItemDoHistorico = InvestimentoDetalhado['historico'][number];

/** `aplicadoInicial` é quanto já estava aplicado no cadastro. */
export type DadosEditarInvestimento = {
  nome: string;
  tipo: string;
  instituicao: string | null;
  aplicadoInicial: ValorApi;
};

export type DadosValor = { valor: ValorApi; data: string };

/** `valor` é quanto caiu na conta. Com `total`, o produto fica zerado, mesmo que ele valesse outra coisa. */
export type DadosResgatar = DadosMovimentacao & { total: boolean };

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

async function escrever(rota: string, metodo: 'POST' | 'PUT' | 'DELETE', dados?: unknown) {
  await api<unknown>(rota, {
    method: metodo,
    body: dados === undefined ? undefined : JSON.stringify(dados),
  });
}

export const editarInvestimento = (produtoId: string, dados: DadosEditarInvestimento) =>
  escrever(ROTAS_INVESTIMENTOS.investimento(produtoId), 'PUT', dados);

export const arquivarInvestimento = (produtoId: string) =>
  escrever(ROTAS_INVESTIMENTOS.arquivar(produtoId), 'POST');

export const desarquivarInvestimento = (produtoId: string) =>
  escrever(ROTAS_INVESTIMENTOS.desarquivar(produtoId), 'POST');

export const excluirInvestimento = (produtoId: string) =>
  escrever(ROTAS_INVESTIMENTOS.investimento(produtoId), 'DELETE');

export const resgatar = (produtoId: string, dados: DadosResgatar) =>
  escrever(ROTAS_INVESTIMENTOS.resgates(produtoId), 'POST', dados);

/** Se já existe um valor naquele dia, substitui. */
export const informarValor = (produtoId: string, dados: DadosValor) =>
  escrever(ROTAS_INVESTIMENTOS.valores(produtoId), 'POST', dados);

/** Uma data que já tem outro valor é recusada. */
export const editarValor = (produtoId: string, valorId: string, dados: DadosValor) =>
  escrever(ROTAS_INVESTIMENTOS.valor(produtoId, valorId), 'PUT', dados);

export const excluirValor = (produtoId: string, valorId: string) =>
  escrever(ROTAS_INVESTIMENTOS.valor(produtoId, valorId), 'DELETE');

/** Receita ou despesa de antes da ADR 0030: é um lançamento comum, e a API de investimentos não a exclui. */
export const excluirLancamentoAntigo = (lancamentoId: string) =>
  escrever(ROTAS_LANCAMENTOS.lancamento(lancamentoId), 'DELETE');
