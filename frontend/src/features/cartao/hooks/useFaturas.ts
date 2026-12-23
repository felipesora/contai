import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ajustarDatas,
  buscarFatura,
  criarCompra,
  criarCompraEmAndamento,
  editarCompra,
  excluirCompra,
  listarFaturas,
  listarParceladas,
  trocarCategoriaDaCompra,
  type Compra,
  type CompraEmAndamento,
  type DadosAjustarDatas,
  type DadosCompraEmAndamento,
  type DadosEditarCompra,
  type DadosNovaCompra,
} from '@/features/cartao/api/faturas';
import { CHAVES } from '@/lib/chavesConsulta';
import type { Mes } from '@/lib/mes';

// Todas começam com a chave dos cartões: invalidar `cartoes` recarrega também as faturas
export function useFaturas(cartaoId: string) {
  return useQuery({
    queryKey: [...CHAVES.cartoes, cartaoId, 'faturas'],
    queryFn: () => listarFaturas(cartaoId),
  });
}

export function useFatura(cartaoId: string, mes: Mes) {
  return useQuery({
    queryKey: [...CHAVES.cartoes, cartaoId, 'faturas', mes],
    queryFn: () => buscarFatura(cartaoId, mes),
  });
}

export function useParceladas(cartaoId: string) {
  return useQuery({
    queryKey: [...CHAVES.cartoes, cartaoId, 'parceladas'],
    queryFn: () => listarParceladas(cartaoId),
  });
}

/**
 * Uma compra muda os totais do cartão e os das categorias, e pode ser a confirmação de uma recorrência: excluí-la faz
 * o previsto voltar.
 *
 * `antesDeAtualizar` sai da tela antes de recarregar: a compra editada pode não estar mais na fatura da tela, que
 * mostraria "Compra não encontrada" antes de navegar.
 */
function useEscrita<TDados, TResultado>(
  acao: (dados: TDados) => Promise<TResultado>,
  antesDeAtualizar?: (resultado: TResultado, dados: TDados) => void,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: acao,
    onSuccess: (resultado, dados) => {
      antesDeAtualizar?.(resultado, dados);
      return Promise.all([
        queryClient.invalidateQueries({ queryKey: CHAVES.cartoes }),
        queryClient.invalidateQueries({ queryKey: CHAVES.categorias }),
        queryClient.invalidateQueries({ queryKey: CHAVES.recorrencias }),
        queryClient.invalidateQueries({ queryKey: CHAVES.painel }),
      ]);
    },
  });
}

export function useCriarCompra(
  cartaoId: string,
  aoConcluir: (compra: Compra, dados: DadosNovaCompra) => void,
) {
  return useEscrita((dados: DadosNovaCompra) => criarCompra(cartaoId, dados), aoConcluir);
}

export function useCriarCompraEmAndamento(
  cartaoId: string,
  aoConcluir: (compra: CompraEmAndamento) => void,
) {
  return useEscrita(
    (dados: DadosCompraEmAndamento) => criarCompraEmAndamento(cartaoId, dados),
    aoConcluir,
  );
}

export function useEditarCompra(compraId: string, aoConcluir: (compra: Compra) => void) {
  return useEscrita((dados: DadosEditarCompra) => editarCompra(compraId, dados), aoConcluir);
}

/** Cada linha tem a sua, para só ela ficar desativada enquanto salva. */
export function useTrocarCategoriaDaCompra(compraId: string) {
  return useEscrita((categoriaId: string | null) => trocarCategoriaDaCompra(compraId, categoriaId));
}

export function useExcluirCompra() {
  return useEscrita((compraId: string) => excluirCompra(compraId));
}

export function useAjustarDatas(cartaoId: string, mes: Mes) {
  return useEscrita((dados: DadosAjustarDatas) => ajustarDatas(cartaoId, mes, dados));
}
