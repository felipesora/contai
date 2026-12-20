import type { Conta } from '@/api/contas';
import { contaPaga } from '@/lib/pagarFatura';

export function contasQuePagam(contas: Conta[]): Conta[] {
  return contas.filter(contaPaga);
}
