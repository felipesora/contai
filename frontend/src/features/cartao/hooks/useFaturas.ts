import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ajustarDatas,
  buscarFatura,
  buscarFaturaDaCompra,
  criarCompra,
  editarCompra,
  excluirCompra,
  listarFaturas,
  pagarFatura,
  trocarCategoriaDaCompra,
  type Compra,
  type DadosAjustarDatas,
  type DadosEditarCompra,
  type DadosNovaCompra,
  type DadosPagar,
} from '@/features/cartao/api/faturas';
import { CHAVES } from '@/lib/chavesConsulta';
import type { Mes } from '@/lib/mes';
import { invalidarDependentesDeLancamentos } from '@/lib/recarregarAposLancamento';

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

/** Sem data válida (null), não busca. */
export function useFaturaDaCompra(cartaoId: string, data: string | null) {
  return useQuery({
    queryKey: [...CHAVES.cartoes, cartaoId, 'fatura-da-compra', data],
    queryFn: () => buscarFaturaDaCompra(cartaoId, data!),
    enabled: data !== null,
    // É só uma ajuda: com erro, o app escolhe a fatura ao salvar
    retry: false,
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
  antesDeAtualizar?: (resultado: TResultado) => void,
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: acao,
    onSuccess: (resultado) => {
      antesDeAtualizar?.(resultado);
      return Promise.all([
        queryClient.invalidateQueries({ queryKey: CHAVES.cartoes }),
        queryClient.invalidateQueries({ queryKey: CHAVES.categorias }),
        queryClient.invalidateQueries({ queryKey: CHAVES.recorrencias }),
      ]);
    },
  });
}

export function useCriarCompra(cartaoId: string, aoConcluir: (compra: Compra) => void) {
  return useEscrita((dados: DadosNovaCompra) => criarCompra(cartaoId, dados), aoConcluir);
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

/**
 * O pagamento é um lançamento, e muda também o saldo e o extrato. Recusado, recarrega as faturas: o total pode ter
 * mudado, ou ela já ter sido paga em outra aba.
 */
export function usePagarFatura(cartaoId: string, mes: Mes) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (dados: DadosPagar) => pagarFatura(cartaoId, mes, dados),
    onSuccess: () => invalidarDependentesDeLancamentos(queryClient),
    onError: () => queryClient.invalidateQueries({ queryKey: CHAVES.cartoes }),
  });
}
