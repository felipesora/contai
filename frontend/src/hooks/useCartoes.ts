import { useQuery } from '@tanstack/react-query';
import { listarCartoes } from '@/api/cartoes';
import { CHAVES } from '@/lib/chavesConsulta';

/** Cartões ativos: as opções de cartão em qualquer tela. */
export function useCartoes() {
  return useQuery({ queryKey: CHAVES.cartoes, queryFn: listarCartoes });
}
