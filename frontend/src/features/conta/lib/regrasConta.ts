import type { Conta, Lancamento, LancamentoDoMes, TipoConta } from '@/features/conta/api/contas';
import { ehNegativo, somar, type ValorApi } from '@/lib/dinheiro';
import { formatarData } from '@/lib/formatadores';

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

/** Com a data, e não "hoje": a edição pode acontecer dias depois de o saldo ser informado. */
export function perguntaMesmoDia(dataReferencia: string): string {
  return `Esse valor já estava no saldo que você informou em ${formatarData(dataReferencia)}?`;
}

/** Título da linha no extrato: a descrição, ou o que o lançamento é quando não tem descrição. */
export function tituloDoLancamento(lancamento: Lancamento): string {
  if (lancamento.tipo === 'SALDO_INICIAL') return 'Saldo inicial';
  if (lancamento.descricao) return lancamento.descricao;
  return rotuloDoTipo(lancamento);
}

/**
 * Selo da linha no extrato. A transferência diz a outra conta: "Transferência para Inter" na conta de
 * origem, "Transferência de Nubank" na de destino. Sem o nome, fica só o sentido, pelo sinal.
 */
export function rotuloDoTipo(lancamento: Lancamento): string {
  switch (lancamento.tipo) {
    case 'RECEITA':
      return 'Receita';
    case 'DESPESA':
      return 'Despesa';
    case 'SALDO_INICIAL':
      return 'Saldo inicial';
    case 'TRANSFERENCIA': {
      const saiu = ehNegativo(lancamento.valor);
      const outra = lancamento.outraConta?.nome;
      if (!outra) return saiu ? 'Transferência enviada' : 'Transferência recebida';
      return saiu ? `Transferência para ${outra}` : `Transferência de ${outra}`;
    }
  }
}

export type TotaisDoMes = { receitas: ValorApi; despesas: ValorApi; diferenca: ValorApi };

/**
 * Totais da tela Lançamentos. Só receita e despesa entram: transferência e investimento não são ganho nem
 * gasto, só mudam o dinheiro de lugar. Lançamento de conta arquivada entra, como nos totais por categoria.
 * As despesas vêm negativas, então a diferença é a soma das duas.
 */
export function totaisDoMes(itens: LancamentoDoMes[]): TotaisDoMes {
  const valoresDo = (tipo: LancamentoDoMes['tipo']) =>
    itens.filter((item) => item.tipo === tipo).map((item) => item.valor);
  const receitas = somar(valoresDo('RECEITA'));
  const despesas = somar(valoresDo('DESPESA'));
  return { receitas, despesas, diferenca: somar([receitas, despesas]) };
}

/** Título da linha na tela Lançamentos: a descrição, ou o que o item é quando não tem descrição. */
export function tituloDoItemDoMes(item: LancamentoDoMes): string {
  if (item.descricao) return item.descricao;
  switch (item.tipo) {
    case 'RECEITA':
      return 'Receita';
    case 'DESPESA':
      return 'Despesa';
    case 'TRANSFERENCIA':
      return item.investimento ? 'Investimento' : 'Transferência';
  }
}

/** "Nubank" na receita e na despesa; "Nubank → Inter" na transferência. */
export function contasDoItem(item: LancamentoDoMes): string {
  return item.contaDestino ? `${item.conta.nome} → ${item.contaDestino.nome}` : item.conta.nome;
}

/** Conta arquivada é só para consulta; na transferência, basta uma das duas estar arquivada. */
export function itemSomenteConsulta(item: LancamentoDoMes): boolean {
  return item.conta.arquivada || item.contaDestino?.arquivada === true;
}
