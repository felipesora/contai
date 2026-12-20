import type { Conta } from '@/api/contas';

/** Conta de investimento não paga fatura: o backend recusa. */
export function contasQuePagam(contas: Conta[]): Conta[] {
  return contas.filter((c) => c.tipo !== 'INVESTIMENTO');
}
