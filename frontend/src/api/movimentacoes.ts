import { api } from '@/api/client';
import { ROTAS_INVESTIMENTOS } from '@/api/rotas';
import type { ValorApi } from '@/lib/dinheiro';

/**
 * Aplicações e resgates de um produto (ADR 0030). A API responde com o detalhe do produto, mas ninguém usa: a escrita
 * recarrega o que está na tela.
 */
export type DadosMovimentacao = {
  contaId: string;
  valor: ValorApi;
  data: string;
  /** Na edição, envie sempre: sem ela, a API apaga a que está gravada. */
  descricao?: string | null;
  /** Só no dia do saldo informado da conta. Ausente: ao criar, vale não; ao editar, fica a resposta gravada. */
  incluidoNoSaldoDaConta?: boolean;
};

/** A conta não muda. */
export type DadosEditarMovimentacao = Omit<DadosMovimentacao, 'contaId'> & {
  descricao: string | null;
};

export async function aplicar(produtoId: string, dados: DadosMovimentacao) {
  await api<unknown>(ROTAS_INVESTIMENTOS.aplicacoes(produtoId), {
    method: 'POST',
    body: JSON.stringify(dados),
  });
}

export async function editarMovimentacao(
  produtoId: string,
  transferenciaId: string,
  dados: DadosEditarMovimentacao,
) {
  await api<unknown>(ROTAS_INVESTIMENTOS.movimentacao(produtoId, transferenciaId), {
    method: 'PUT',
    body: JSON.stringify(dados),
  });
}

export async function excluirMovimentacao(produtoId: string, transferenciaId: string) {
  await api<void>(ROTAS_INVESTIMENTOS.movimentacao(produtoId, transferenciaId), {
    method: 'DELETE',
  });
}
