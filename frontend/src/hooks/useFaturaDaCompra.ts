import { useQuery } from '@tanstack/react-query';
import { buscarFaturaDaCompra } from '@/api/cartoes';
import { CHAVES } from '@/lib/chavesConsulta';

/** Em que fatura cai uma compra nessa data. Sem data válida (null) ou sem cartão (""), não busca. */
export function useFaturaDaCompra(cartaoId: string, data: string | null) {
  return useQuery({
    queryKey: [...CHAVES.cartoes, cartaoId, 'fatura-da-compra', data],
    queryFn: () => buscarFaturaDaCompra(cartaoId, data!),
    enabled: data !== null && cartaoId !== '',
    // É só uma ajuda: com erro, o app escolhe a fatura ao salvar
    retry: false,
  });
}
