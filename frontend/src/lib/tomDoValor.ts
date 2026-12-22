/** A cor de um valor numa lista: verde para o que entra, vermelho para o gasto; o resto fica na cor do texto. */
export type TomDoValor = 'receita' | 'despesa' | 'neutro';

/**
 * Pelo tipo do lançamento, e não pelo sinal: a transferência e o investimento saem negativos da conta de origem, mas
 * não são gasto; o saldo inicial pode ser negativo, mas é só o ponto de partida.
 */
export function tomDoTipo(tipo: string): TomDoValor {
  if (tipo === 'RECEITA') return 'receita';
  if (tipo === 'DESPESA' || tipo === 'PAGAMENTO_FATURA') return 'despesa';
  return 'neutro';
}
