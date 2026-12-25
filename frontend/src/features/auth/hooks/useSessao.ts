import { useQuery, type QueryClient } from '@tanstack/react-query';
import { buscarSessao } from '@/features/auth/api/auth';

export const CHAVE_SESSAO = ['sessao'] as const;

/** `buscarAoMontar: false` usa a sessão que o app já tem, sem conferir de novo na API a cada vez que a tela abre. */
export function useSessao({ buscarAoMontar = true } = {}) {
  return useQuery({
    queryKey: CHAVE_SESSAO,
    queryFn: buscarSessao,
    refetchOnMount: buscarAoMontar,
  });
}

export function encerrarSessaoNoCache(queryClient: QueryClient) {
  queryClient.setQueryData(CHAVE_SESSAO, null);
  queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== CHAVE_SESSAO[0] });
}
