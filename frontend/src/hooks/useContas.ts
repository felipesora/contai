import { useQuery } from '@tanstack/react-query';
import { listarContas } from '@/api/contas';
import { CHAVES } from '@/lib/chavesConsulta';

/** Contas ativas: as opções de conta em qualquer tela. */
export function useContas() {
  return useQuery({ queryKey: CHAVES.contas, queryFn: listarContas });
}
