import { api } from '@/api/client';
import { ROTAS_RECORRENCIAS } from '@/api/rotas';
import type { ValorApi } from '@/lib/dinheiro';
import type { Mes } from '@/lib/mes';

/**
 * O que os diálogos precisam de uma ocorrência de recorrência para confirmá-la. Recorrências e painel trazem cada um
 * o seu formato da API, e os dois cabem aqui.
 */
export type PrevistoAConfirmar = {
  recorrenciaId: string;
  /** O mês da regra, e não o da data (ADR 0026). */
  mesReferencia: Mes;
  nome: string;
  tipo: 'RECEITA' | 'DESPESA';
  /** Com sinal. */
  valor: ValorApi;
  /** Conta ou cartão: o outro é null. */
  conta: { id: string; nome: string; arquivada: boolean } | null;
  cartao: { id: string; nome: string; arquivado: boolean } | null;
};

export type DadosConfirmar = {
  /** Com o sinal do tipo (ADR 0022). */
  valor: ValorApi;
  data: string;
  contaId: string;
  incluidoNoSaldoInicial: boolean;
};

/** No cartão: cria uma compra, e o saldo só muda quando a fatura é paga. */
export type DadosConfirmarNoCartao = { valor: ValorApi; data: string; cartaoId: string };

export type AlvoDoPrevisto = Pick<PrevistoAConfirmar, 'recorrenciaId' | 'mesReferencia'>;

export const rotaDoPrevisto = ({ recorrenciaId, mesReferencia }: AlvoDoPrevisto, acao: string) =>
  ROTAS_RECORRENCIAS.previsto(recorrenciaId, mesReferencia, acao);

/**
 * Cria o lançamento ou a compra e liga o mês a ele. Já confirmado, pulado, data futura, conta ou cartão arquivado, ou
 * fatura já paga: 422.
 */
export async function confirmarPrevisto(
  alvo: AlvoDoPrevisto,
  dados: DadosConfirmar | DadosConfirmarNoCartao,
) {
  await api<unknown>(rotaDoPrevisto(alvo, 'confirmar'), {
    method: 'POST',
    body: JSON.stringify(dados),
  });
}
