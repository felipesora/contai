import { useQuery } from '@tanstack/react-query';
import { buscarFaturasEmAberto } from '@/features/cartao/api/cartoes';

/**
 * Sem parâmetros (regra incompleta), não busca. A chave fica fora de `cartoes`: a resposta não depende dos cartões
 * gravados, então nenhuma escrita precisa recarregá-la.
 */
export function useFaturasEmAberto(parametros: Record<string, string> | null) {
  return useQuery({
    queryKey: ['faturas-em-aberto', parametros],
    queryFn: () => buscarFaturasEmAberto(parametros!),
    enabled: parametros !== null,
    // É uma ajuda do formulário: com erro, a pessoa vê o aviso logo e pode salvar assim mesmo
    retry: false,
  });
}
