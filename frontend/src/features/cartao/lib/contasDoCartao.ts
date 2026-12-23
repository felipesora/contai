import type { Conta } from '@/api/contas';
import { ehContaComum } from '@/lib/contaComum';

export function contasQuePagam(contas: Conta[]): Conta[] {
  return contas.filter(ehContaComum);
}
