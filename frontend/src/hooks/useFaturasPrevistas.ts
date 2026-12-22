import { useQuery } from '@tanstack/react-query';
import { listarFaturasPrevistas } from '@/api/faturasPrevistas';
import { CHAVES } from '@/lib/chavesConsulta';

/** Começa com a chave do painel, que toda escrita de cartão, compra e recorrência já invalida. */
export function useFaturasPrevistas() {
  return useQuery({
    queryKey: [...CHAVES.painel, 'faturas-previstas'],
    queryFn: listarFaturasPrevistas,
  });
}
