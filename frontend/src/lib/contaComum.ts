import type { Conta } from '@/api/contas';

/**
 * Corrente, poupança ou dinheiro. Só elas recebem receita, despesa e recorrência e pagam fatura: num investimento, o
 * dinheiro entra e sai por transferência (ADR 0030). O backend recusa o resto.
 */
export const ehContaComum = (conta: Pick<Conta, 'tipo'>) => conta.tipo !== 'INVESTIMENTO';
