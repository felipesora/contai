import { useQuery } from '@tanstack/react-query';
import { buscarPrimeiraData } from '@/features/recorrencia/api/recorrencias';

/**
 * Sem parâmetros (regra incompleta), não busca. A chave fica fora de `recorrencias`: a resposta não depende das
 * recorrências gravadas, então nenhuma escrita precisa recarregá-la.
 */
export function usePrimeiraData(parametros: Record<string, string> | null) {
  return useQuery({
    queryKey: ['primeira-data', parametros],
    queryFn: () => buscarPrimeiraData(parametros!),
    enabled: parametros !== null,
    // É só uma ajuda: com erro, o aviso some, sem tentar de novo
    retry: false,
  });
}
