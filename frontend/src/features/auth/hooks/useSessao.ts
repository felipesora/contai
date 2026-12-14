import { useQuery, type QueryClient } from '@tanstack/react-query';
import { buscarSessao } from '@/features/auth/api/auth';

export const CHAVE_SESSAO = ['sessao'] as const;

export function useSessao() {
  return useQuery({ queryKey: CHAVE_SESSAO, queryFn: buscarSessao });
}

export function encerrarSessaoNoCache(queryClient: QueryClient) {
  queryClient.setQueryData(CHAVE_SESSAO, null);
  queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== CHAVE_SESSAO[0] });
}
