import type { Conta, Lancamento, TipoConta } from '@/features/conta/api/contas';
import { somar, type ValorApi } from '@/lib/dinheiro';

export const ROTULOS_TIPO_CONTA: Record<TipoConta, string> = {
  CORRENTE: 'Conta corrente',
  POUPANCA: 'Poupança',
  DINHEIRO: 'Dinheiro',
  INVESTIMENTO: 'Investimento',
};

/** Saldo disponível: soma das contas, sem investimento (o dinheiro aplicado não está à mão). */
export function saldoDisponivel(contas: Conta[]): ValorApi {
  return somar(contas.filter((c) => c.tipo !== 'INVESTIMENTO').map((c) => c.saldoAtual));
}

/** Onde a data do lançamento cai em relação à data de referência do saldo informado (ADR 0022). */
export type PosicaoNaReferencia = 'antes' | 'mesmoDia' | 'depois';

/** Datas ISO ("2026-12-05") se comparam como texto. */
export function posicaoNaReferencia(data: string, dataReferencia: string): PosicaoNaReferencia {
  if (data < dataReferencia) return 'antes';
  if (data === dataReferencia) return 'mesmoDia';
  return 'depois';
}

export const AVISO_LANCAMENTO_ANTERIOR =
  'Esse lançamento é de antes do saldo que você informou, então não muda o saldo atual. Ele só entra no histórico do mês.';

export const PERGUNTA_MESMO_DIA = 'Esse valor já estava no saldo que você informou hoje?';

/** Título da linha no extrato: a descrição, ou o que o lançamento é quando não tem descrição. */
export function tituloDoLancamento(lancamento: Lancamento): string {
  if (lancamento.tipo === 'SALDO_INICIAL') return 'Saldo inicial';
  if (lancamento.descricao) return lancamento.descricao;
  switch (lancamento.tipo) {
    case 'RECEITA':
      return 'Receita';
    case 'DESPESA':
      return 'Despesa';
    case 'TRANSFERENCIA':
      return 'Transferência';
  }
}

/** Selo da linha no extrato. */
export function rotuloDoTipo(lancamento: Lancamento): string {
  switch (lancamento.tipo) {
    case 'RECEITA':
      return 'Receita';
    case 'DESPESA':
      return 'Despesa';
    case 'SALDO_INICIAL':
      return 'Saldo inicial';
    case 'TRANSFERENCIA':
      return lancamento.valor.startsWith('-') ? 'Transferência enviada' : 'Transferência recebida';
  }
}
