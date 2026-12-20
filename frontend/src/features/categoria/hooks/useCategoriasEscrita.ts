import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  arquivarCategoria,
  criarCategoria,
  desarquivarCategoria,
  excluirCategoria,
  listarCategoriasArquivadas,
  listarTotaisDoMes,
  renomearCategoria,
  type DadosNovaCategoria,
} from '@/api/categorias';
import { CHAVES } from '@/lib/chavesConsulta';
import type { Mes } from '@/lib/mes';

export function useCategoriasArquivadas() {
  return useQuery({ queryKey: CHAVES.categoriasArquivadas, queryFn: listarCategoriasArquivadas });
}

export function useTotaisDoMes(mes: Mes) {
  return useQuery({ queryKey: CHAVES.totaisDoMes(mes), queryFn: () => listarTotaisDoMes(mes) });
}

/** Toda escrita invalida `categorias`: a lista de ativas, a de arquivadas e os totais começam com ela. */
function useEscrita<TDados, TResultado>(
  acao: (dados: TDados) => Promise<TResultado>,
  { invalidarLancamentos = false } = {},
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: acao,
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: CHAVES.categorias }),
        queryClient.invalidateQueries({ queryKey: CHAVES.painel }),
        invalidarLancamentos && queryClient.invalidateQueries({ queryKey: CHAVES.extrato }),
        invalidarLancamentos &&
          queryClient.invalidateQueries({ queryKey: CHAVES.lancamentosDoMes }),
        invalidarLancamentos && queryClient.invalidateQueries({ queryKey: CHAVES.recorrencias }),
        invalidarLancamentos && queryClient.invalidateQueries({ queryKey: CHAVES.cartoes }),
      ]),
  });
}

export function useCriarCategoria() {
  return useEscrita((dados: DadosNovaCategoria) => criarCategoria(dados));
}

/**
 * O extrato, os lançamentos do mês e as recorrências mostram o nome da categoria: o nome novo precisa
 * aparecer lá também.
 */
export function useRenomearCategoria(categoriaId: string) {
  return useEscrita((nome: string) => renomearCategoria(categoriaId, nome), {
    invalidarLancamentos: true,
  });
}

export function useArquivarCategoria() {
  return useEscrita((categoriaId: string) => arquivarCategoria(categoriaId));
}

export function useDesarquivarCategoria() {
  return useEscrita((categoriaId: string) => desarquivarCategoria(categoriaId));
}

export function useExcluirCategoria() {
  return useEscrita((categoriaId: string) => excluirCategoria(categoriaId));
}
