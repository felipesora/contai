import type { Conta } from '@/api/contas';

/** Conta de investimento não paga fatura: o backend recusa. */
export const contaPaga = (conta: Conta) => conta.tipo !== 'INVESTIMENTO';

export function contasQuePagam(contas: Conta[]): Conta[] {
  return contas.filter(contaPaga);
}
