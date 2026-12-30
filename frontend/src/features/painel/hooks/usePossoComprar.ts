import { skipToken, useQuery } from '@tanstack/react-query';
import { buscarPossoComprar, type PedidoDeCompra } from '@/features/painel/api/possoComprar';
import { CHAVES } from '@/lib/chavesConsulta';

/** Sem pedido, não busca. Começa com a chave do painel: qualquer lançamento ou pagamento muda a resposta. */
export function usePossoComprar(pedido: PedidoDeCompra | null) {
  return useQuery({
    queryKey: [...CHAVES.painel, 'posso-comprar', pedido],
    queryFn: pedido ? () => buscarPossoComprar(pedido) : skipToken,
  });
}
